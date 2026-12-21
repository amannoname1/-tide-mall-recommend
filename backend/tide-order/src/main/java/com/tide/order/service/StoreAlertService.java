package com.tide.order.service;

import com.tide.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StoreAlertService {
    private final JdbcTemplate db;
    private static final Set<String> KINDS = Set.of("price", "stock", "drop");

    public void subscribe(long userId, String kind, Long subject, String label, BigDecimal target) {
        if (kind == null || !KINDS.contains(kind) || subject == null || subject <= 0) {
            throw new BizException(400, "提醒参数无效");
        }
        String size = "stock".equals(kind) && label != null ? label.trim() : "";
        if (size.length() > 10) throw new BizException(400, "尺码无效");
        if ("price".equals(kind) && (target == null || target.signum() <= 0
                || target.compareTo(new BigDecimal("99999999.99")) > 0)) {
            throw new BizException(400, "请输入有效的目标价格");
        }
        boolean valid = switch (kind) {
            case "drop" -> exists("SELECT COUNT(*) FROM t_drop WHERE id=? AND status<>2 AND end_time>NOW()", subject);
            case "stock" -> !size.isEmpty() && exists(
                    "SELECT COUNT(*) FROM t_product_size WHERE product_id=? AND size_label=?", subject, size);
            default -> exists("SELECT COUNT(*) FROM t_product WHERE id=? AND status=1", subject);
        };
        if (!valid) throw new BizException(400, "该商品、尺码或发售已不可订阅");
        db.update("""
                INSERT INTO t_store_alert (user_id, kind, subject_id, size_label, target_price)
                VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE
                sent_at=IF(target_price <=> VALUES(target_price), sent_at, NULL),
                target_price=VALUES(target_price)
                """, userId, kind, subject, size, "price".equals(kind) ? target : null);
    }

    public boolean follows(long userId, long id) {
        return exists("SELECT COUNT(*) FROM t_shop_follow WHERE user_id=? AND shop_id=?", userId, id);
    }

    @Transactional
    public void follow(long userId, long id, boolean following) {
        if (!exists("SELECT COUNT(*) FROM t_shop WHERE id=? AND status=1", id)) {
            throw new BizException(404, "店铺不存在");
        }
        int changed = following
                ? db.update("INSERT IGNORE INTO t_shop_follow (user_id, shop_id) VALUES (?,?)", userId, id)
                : db.update("DELETE FROM t_shop_follow WHERE user_id=? AND shop_id=?", userId, id);
        if (changed == 1) {
            db.update("UPDATE t_shop SET follower_count=GREATEST(0, COALESCE(follower_count,0)+?) WHERE id=?",
                    following ? 1 : -1, id);
        }
    }

    @Scheduled(initialDelay = 15000, fixedDelay = 60000)
    @Transactional
    public void publishReadyAlerts() {
        var ready = db.queryForList("""
                SELECT a.id, a.user_id, a.kind, a.size_label, COALESCE(p.name, d.title) AS item_name
                  FROM t_store_alert a
                  LEFT JOIN t_product p ON a.kind<>'drop' AND p.id=a.subject_id AND p.status=1
                  LEFT JOIN t_product_size s ON a.kind='stock' AND s.product_id=p.id
                       AND CAST(s.size_label AS BINARY)=CAST(a.size_label AS BINARY)
                  LEFT JOIN t_drop d ON a.kind='drop' AND d.id=a.subject_id
                 WHERE a.sent_at IS NULL AND (
                    (a.kind='price' AND p.price<=a.target_price)
                    OR (a.kind='stock' AND s.stock>0 AND p.stock>0)
                    OR (a.kind='drop' AND d.status<>2 AND NOW()>=d.start_time AND NOW()<d.end_time))
                ORDER BY a.id LIMIT 200 FOR UPDATE
                """);
        for (var row : ready) {
            String title = switch (row.get("kind").toString()) {
                case "price" -> "商品已达到目标价";
                case "stock" -> "关注尺码已补货";
                default -> "限量发售已开始";
            };
            String label = row.get("size_label").toString();
            String content = row.get("item_name") + (label.isEmpty() ? "" : " · " + label + " 码");
            db.update("INSERT INTO t_message (user_id,type,title,content) VALUES (?,2,?,?)",
                    row.get("user_id"), title, content);
            db.update("UPDATE t_store_alert SET sent_at=NOW() WHERE id=?", row.get("id"));
        }
    }

    private boolean exists(String sql, Object... params) {
        return db.queryForObject(sql, Long.class, params) > 0;
    }
}
