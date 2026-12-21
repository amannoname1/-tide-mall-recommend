package com.tide.order.service;

import com.tide.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OrderReturnService {
    private final JdbcTemplate db;

    public List<Map<String, Object>> list(long userId, int role, boolean seller) {
        String select = """
                SELECT r.id, r.order_item_id AS itemId, r.order_id AS orderId, r.reason,
                       r.tracking_no AS trackingNo, r.decision, r.status, r.refund_amount AS refundAmount,
                       r.updated_at AS updatedAt, i.product_name AS productName, i.size_label AS sizeLabel,
                       o.order_no AS orderNo
                  FROM t_order_return r
                  JOIN t_order_item i ON i.id=r.order_item_id
                  JOIN t_order o ON o.id=r.order_id
                """;
        if (seller && role == 1) return db.queryForList(select + " ORDER BY r.id DESC");
        return db.queryForList(select + (seller ? " WHERE r.seller_id=?" : " WHERE r.buyer_id=?")
                + " ORDER BY r.id DESC", userId);
    }

    @Transactional
    public void request(long userId, long itemId, String reason) {
        String note = required(reason, 300, "请填写退货原因");
        var rows = db.queryForList("""
                SELECT o.id, COALESCE(i.seller_id,s.owner_id) AS seller_id
                  FROM t_order_item i JOIN t_order o ON o.id=i.order_id
                  LEFT JOIN t_product p ON p.id=i.product_id
                  LEFT JOIN t_shop s ON s.id=p.shop_id
                 WHERE i.id=? AND o.user_id=? AND o.status=3
                """, itemId, userId);
        if (rows.isEmpty()) throw new BizException(404, "只有已完成订单的商品可以申请退货");
        var item = rows.get(0);
        int created = db.update("""
                INSERT IGNORE INTO t_order_return (order_item_id, order_id, buyer_id, seller_id, reason)
                VALUES (?,?,?,?,?)
                """, itemId, item.get("id"), userId, item.get("seller_id"), note);
        if (created == 0) throw new BizException(409, "这件商品已有售后申请");
    }

    @Transactional
    public void act(long userId, int role, long id, String type, String detail) {
        if (type == null) throw new BizException(400, "请选择售后操作");
        var rows = db.queryForList("SELECT * FROM t_order_return WHERE id=? FOR UPDATE", id);
        if (rows.isEmpty()) throw new BizException(404, "售后申请不存在");
        var row = rows.get(0);
        boolean buyer = Objects.equals(((Number) row.get("buyer_id")).longValue(), userId);
        boolean seller = role == 1 || (row.get("seller_id") instanceof Number owner && owner.longValue() == userId);
        String status = row.get("status").toString();
        switch (type) {
            case "approve" -> {
                require(seller, status, "requested");
                String address = required(detail, 300, "请填写退货地址和收件信息");
                db.update("UPDATE t_order_return SET status='approved', decision=? WHERE id=?", address, id);
            }
            case "reject" -> {
                require(seller, status, "requested");
                String reason = required(detail, 300, "请填写拒绝原因");
                db.update("UPDATE t_order_return SET status='rejected', decision=? WHERE id=?", reason, id);
            }
            case "ship" -> {
                require(buyer, status, "approved");
                String tracking = required(detail, 80, "请填写退货运单号");
                db.update("UPDATE t_order_return SET status='shipped', tracking_no=? WHERE id=?", tracking, id);
            }
            case "refund" -> {
                require(seller, status, "shipped");
                refund(id, row);
            }
            default -> throw new BizException(400, "无效的售后操作");
        }
    }

    private void refund(long id, Map<String, Object> row) {
        var order = db.queryForMap("SELECT total_amount FROM t_order WHERE id=? FOR UPDATE", row.get("order_id"));
        var lines = db.queryForList("""
                SELECT id, seller_id, COALESCE(price*quantity,0) AS gross
                  FROM t_order_item WHERE order_id=? ORDER BY id
                """, row.get("order_id"));
        BigDecimal gross = lines.stream().map(line -> (BigDecimal) line.get("gross"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = (BigDecimal) order.get("total_amount");
        BigDecimal preceding = BigDecimal.ZERO;
        for (var line : lines) {
            BigDecimal lineGross = (BigDecimal) line.get("gross");
            BigDecimal cumulative = preceding.add(lineGross);
            if (Objects.equals(line.get("id"), row.get("order_item_id"))) {
                BigDecimal amount = gross.signum() == 0 ? BigDecimal.ZERO
                        : paid.multiply(cumulative).divide(gross, 2, RoundingMode.DOWN)
                        .subtract(paid.multiply(preceding).divide(gross, 2, RoundingMode.DOWN));
                if (line.get("seller_id") != null) {
                    int debited = db.update("""
                            UPDATE t_user SET balance=balance-? WHERE id=? AND balance>=?
                            """, lineGross, line.get("seller_id"), lineGross);
                    if (debited == 0) throw new BizException(409, "卖家余额不足，补足余额后可退款");
                }
                int credited = db.update("UPDATE t_user SET balance=COALESCE(balance,0)+? WHERE id=?",
                        amount, row.get("buyer_id"));
                if (credited == 0) throw new BizException(404, "买家账户不存在");
                db.update("UPDATE t_order_return SET status='refunded', refund_amount=? WHERE id=?", amount, id);
                db.update("INSERT INTO t_message (user_id,type,title,content) VALUES (?,0,'售后退款已到账',?)",
                        row.get("buyer_id"), "退货退款 ¥" + amount + " 已退回商城余额");
                return;
            }
            preceding = cumulative;
        }
        throw new BizException(404, "原订单明细不存在");
    }

    private void require(boolean authorized, String status, String expected) {
        if (!authorized) throw new BizException(403, "无权处理此售后申请");
        if (!expected.equals(status)) throw new BizException(409, "售后状态已更新，请刷新");
    }

    private String required(String text, int max, String message) {
        if (text == null || text.isBlank() || text.trim().length() > max) throw new BizException(400, message);
        return text.trim();
    }
}
