package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.CouponTemplate;
import com.tide.common.entity.Product;
import com.tide.common.entity.UserCoupon;
import com.tide.common.exception.BizException;
import com.tide.order.mapper.CouponTemplateMapper;
import com.tide.order.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 优惠券服务。
 *
 * <h3>两层结构</h3>
 * <ul>
 *   <li>{@code t_coupon_template} —— 券模板，管理员配置的活动</li>
 *   <li>{@code t_user_coupon} —— 用户券包，每人领取后生成自己的副本</li>
 * </ul>
 *
 * <h3>关键规则（也是答辩容易被问的点）</h3>
 * <ol>
 *   <li><b>库存并发安全</b>：领券时用条件更新
 *       {@code UPDATE ... SET issued_count = issued_count + 1 WHERE issued_count < total_count}，
 *       靠数据库原子性防止超发；</li>
 *   <li><b>每人限领</b>：统计该用户已领张数，超过 limitPerUser 拒绝；</li>
 *   <li><b>券面快照</b>：领取时把面额、门槛复制进用户券，
 *       模板后续被改也不影响已领的券；</li>
 *   <li><b>折扣上限</b>：折扣券按 {@code min(原价 × (1-折扣), maxDiscount)} 计算，
 *       否则大额订单会减出一个不合理的天文数字；</li>
 *   <li><b>应付金额不为负</b>：满减超过订单金额时，最多减到 0.01 元。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponTemplateMapper templateMapper;
    private final UserCouponMapper userCouponMapper;

    /** 实付最低金额，避免优惠后变成 0 或负数 */
    private static final BigDecimal MIN_PAY = new BigDecimal("0.01");

    // ==================== 领券 ====================

    /**
     * 领取优惠券
     */
    @Transactional
    public Map<String, Object> claim(Long userId, Long templateId) {
        Map<String, Object> out = new LinkedHashMap<>();

        CouponTemplate t = templateMapper.selectById(templateId);
        if (t == null || t.getStatus() == null || t.getStatus() != 1) {
            throw new BizException(400, "优惠券不存在或已下架");
        }

        // 活动时间校验
        LocalDateTime now = LocalDateTime.now();
        if (t.getStartAt() != null && now.isBefore(t.getStartAt())) {
            throw new BizException(400, "活动尚未开始");
        }
        if (t.getEndAt() != null && now.isAfter(t.getEndAt())) {
            throw new BizException(400, "活动已结束");
        }

        // 每人限领校验
        Long mine = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getTemplateId, templateId));
        int limit = t.getLimitPerUser() == null ? 1 : t.getLimitPerUser();
        if (mine != null && mine >= limit) {
            throw new BizException(400, "每人限领 " + limit + " 张，你已达到上限");
        }

        // 库存校验 + 原子扣减（防超发）
        int total = t.getTotalCount() == null ? 0 : t.getTotalCount();
        if (total > 0) {
            int updated = templateMapper.update(null, new LambdaUpdateWrapper<CouponTemplate>()
                    .eq(CouponTemplate::getId, templateId)
                    .setSql("issued_count = issued_count + 1")
                    .apply("issued_count < total_count"));
            if (updated == 0) {
                throw new BizException(400, "手慢了，优惠券已被领完");
            }
        } else {
            templateMapper.update(null, new LambdaUpdateWrapper<CouponTemplate>()
                    .eq(CouponTemplate::getId, templateId)
                    .setSql("issued_count = issued_count + 1"));
        }

        // 生成用户券（快照券面信息）
        int validDays = t.getValidDays() == null ? 7 : t.getValidDays();
        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setTemplateId(templateId);
        uc.setName(t.getName());
        uc.setType(t.getType());
        uc.setThreshold(t.getThreshold());
        uc.setAmount(t.getAmount());
        uc.setDiscount(t.getDiscount());
        uc.setMaxDiscount(t.getMaxDiscount());
        uc.setStyleScope(t.getStyleScope());
        uc.setStatus(UserCoupon.UNUSED);
        uc.setStartAt(now);
        // 有效期同时受"领取后N天"和"活动结束时间"约束，取更早的那个
        LocalDateTime expire = now.plusDays(validDays);
        if (t.getEndAt() != null && t.getEndAt().isBefore(expire)) {
            expire = t.getEndAt();
        }
        uc.setExpireAt(expire);
        uc.setCreatedAt(now);
        userCouponMapper.insert(uc);

        log.info("用户 {} 领取优惠券: {} (templateId={})", userId, t.getName(), templateId);

        out.put("success", true);
        out.put("message", "领取成功，可在「我的券包」查看");
        out.put("userCouponId", uc.getId());
        return out;
    }

    // ==================== 查询 ====================

    /**
     * 领券中心：所有可领的券，附带"我领了几张 / 是否还能领"
     */
    public List<Map<String, Object>> center(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        List<CouponTemplate> list = templateMapper.selectList(new LambdaQueryWrapper<CouponTemplate>()
                .eq(CouponTemplate::getStatus, 1)
                .and(w -> w.isNull(CouponTemplate::getEndAt).or().ge(CouponTemplate::getEndAt, now))
                // 排序：满减券优先（type=1），再按门槛从低到高。
                // 折扣券门槛通常为 0，若只按门槛排会把折扣券顶到最前面，
                // 而用户更关心"满多少减多少"的直观优惠。
                .orderByAsc(CouponTemplate::getType)
                .orderByAsc(CouponTemplate::getThreshold));

        List<Map<String, Object>> out = new ArrayList<>();
        for (CouponTemplate t : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("type", t.getType());
            m.put("threshold", t.getThreshold());
            m.put("amount", t.getAmount());
            m.put("discount", t.getDiscount());
            m.put("maxDiscount", t.getMaxDiscount());
            m.put("styleScope", t.getStyleScope());
            m.put("description", t.getDescription());
            m.put("endAt", t.getEndAt());
            m.put("totalCount", t.getTotalCount());
            m.put("issuedCount", t.getIssuedCount());

            int total = t.getTotalCount() == null ? 0 : t.getTotalCount();
            int issued = t.getIssuedCount() == null ? 0 : t.getIssuedCount();
            m.put("remain", total > 0 ? Math.max(total - issued, 0) : null);
            m.put("soldOut", total > 0 && issued >= total);

            Long mine = userId == null ? 0L : userCouponMapper.selectCount(
                    new LambdaQueryWrapper<UserCoupon>()
                            .eq(UserCoupon::getUserId, userId)
                            .eq(UserCoupon::getTemplateId, t.getId()));
            int limit = t.getLimitPerUser() == null ? 1 : t.getLimitPerUser();
            m.put("myCount", mine == null ? 0 : mine);
            m.put("claimed", mine != null && mine >= limit);
            m.put("limitPerUser", limit);
            out.add(m);
        }
        return out;
    }

    /**
     * 我的券包
     *
     * @param status null=全部, 0=未使用, 1=已使用, 2=已过期
     */
    public List<Map<String, Object>> myCoupons(Long userId, Integer status) {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<UserCoupon> qw = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId);
        if (status != null) {
            qw.eq(UserCoupon::getStatus, status);
        }
        qw.orderByDesc(UserCoupon::getCreatedAt);

        List<UserCoupon> list = userCouponMapper.selectList(qw);
        List<Map<String, Object>> out = new ArrayList<>();
        for (UserCoupon c : list) {
            // 惰性过期：查询时发现已过期就标记，省掉定时任务的复杂度
            boolean expired = c.getStatus() == UserCoupon.UNUSED
                    && c.getExpireAt() != null && c.getExpireAt().isBefore(now);
            if (expired) {
                markExpired(c.getId());
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("templateId", c.getTemplateId());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("threshold", c.getThreshold());
            m.put("amount", c.getAmount());
            m.put("discount", c.getDiscount());
            m.put("maxDiscount", c.getMaxDiscount());
            m.put("styleScope", c.getStyleScope());
            m.put("status", expired ? UserCoupon.EXPIRED : c.getStatus());
            m.put("startAt", c.getStartAt());
            m.put("expireAt", c.getExpireAt());
            m.put("usedAt", c.getUsedAt());
            m.put("orderId", c.getOrderId());
            out.add(m);
        }
        return out;
    }

    /**
     * 结算时可用券列表：每张券都算出"能减多少"
     *
     * @param orderAmount 优惠前订单金额
     * @param styleTags   订单涉及的风格（用于判断券的适用范围）
     */
    public List<Map<String, Object>> availableFor(Long userId, BigDecimal orderAmount, List<String> styleTags) {
        LocalDateTime now = LocalDateTime.now();
        List<UserCoupon> list = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, UserCoupon.UNUSED)
                .ge(UserCoupon::getExpireAt, now)
                .orderByAsc(UserCoupon::getExpireAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (UserCoupon c : list) {
            BigDecimal discount = computeDiscount(c, orderAmount, styleTags);
            boolean usable = discount != null;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("threshold", c.getThreshold());
            m.put("amount", c.getAmount());
            m.put("discount", c.getDiscount());
            m.put("maxDiscount", c.getMaxDiscount());
            m.put("styleScope", c.getStyleScope());
            m.put("expireAt", c.getExpireAt());
            m.put("usable", usable);
            m.put("discountAmount", usable ? discount : BigDecimal.ZERO);
            m.put("reason", usable ? null : reasonOf(c, orderAmount, styleTags));
            out.add(m);
        }
        // 可用的排前面，且减得多的优先
        out.sort((a, b) -> {
            boolean ua = (boolean) a.get("usable");
            boolean ub = (boolean) b.get("usable");
            if (ua != ub) {
                return ua ? -1 : 1;
            }
            return ((BigDecimal) b.get("discountAmount")).compareTo((BigDecimal) a.get("discountAmount"));
        });
        return out;
    }

    /**
     * 计算某张券对某订单的减免金额
     *
     * @return 减免金额；不可用时返回 null
     */
    public BigDecimal computeDiscount(UserCoupon c, BigDecimal orderAmount, List<String> styleTags) {
        if (c == null || orderAmount == null) {
            return null;
        }
        if (c.getStatus() != null && c.getStatus() != UserCoupon.UNUSED) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        if (c.getExpireAt() != null && c.getExpireAt().isBefore(now)) {
            return null;
        }
        // 门槛
        BigDecimal threshold = c.getThreshold() == null ? BigDecimal.ZERO : c.getThreshold();
        if (orderAmount.compareTo(threshold) < 0) {
            return null;
        }
        // 风格范围
        if (StringUtils.hasText(c.getStyleScope())) {
            boolean match = false;
            if (styleTags != null) {
                for (String s : c.getStyleScope().split(",")) {
                    if (styleTags.contains(s.trim())) {
                        match = true;
                        break;
                    }
                }
            }
            if (!match) {
                return null;
            }
        }

        BigDecimal discount;
        if (c.getType() != null && c.getType() == CouponTemplate.TYPE_DISCOUNT
                && c.getDiscount() != null) {
            // 折扣券：原价 ×(1-折扣率)，再与上限比较
            BigDecimal off = orderAmount.multiply(BigDecimal.ONE.subtract(c.getDiscount()));
            if (c.getMaxDiscount() != null && off.compareTo(c.getMaxDiscount()) > 0) {
                off = c.getMaxDiscount();
            }
            discount = off;
        } else {
            discount = c.getAmount() == null ? BigDecimal.ZERO : c.getAmount();
        }

        // 优惠后不能低于 MIN_PAY
        BigDecimal maxOff = orderAmount.subtract(MIN_PAY);
        if (discount.compareTo(maxOff) > 0) {
            discount = maxOff;
        }
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            discount = BigDecimal.ZERO;
        }
        return discount.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 不可用原因（给前端展示，用户体验更好）
     */
    private String reasonOf(UserCoupon c, BigDecimal orderAmount, List<String> styleTags) {
        BigDecimal threshold = c.getThreshold() == null ? BigDecimal.ZERO : c.getThreshold();
        if (orderAmount.compareTo(threshold) < 0) {
            return "差 ¥" + threshold.subtract(orderAmount).setScale(2, RoundingMode.HALF_UP) + " 可用";
        }
        if (StringUtils.hasText(c.getStyleScope())) {
            return "仅限「" + c.getStyleScope() + "」风格商品";
        }
        return "当前不可用";
    }

    // ==================== 核销 / 退回 ====================

    /**
     * 核销（下单时调用）
     */
    @Transactional
    public void use(Long userCouponId, Long userId, Long orderId) {
        int updated = userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .eq(UserCoupon::getId, userCouponId)
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, UserCoupon.UNUSED)
                .set(UserCoupon::getStatus, UserCoupon.USED)
                .set(UserCoupon::getUsedAt, LocalDateTime.now())
                .set(UserCoupon::getOrderId, orderId));
        if (updated == 0) {
            throw new BizException(400, "优惠券已被使用或已失效");
        }
    }

    /**
     * 退回（取消订单时调用）
     */
    @Transactional
    public void restore(Long userCouponId) {
        if (userCouponId == null) {
            return;
        }
        UserCoupon c = userCouponMapper.selectById(userCouponId);
        if (c == null) {
            return;
        }
        // 已过期的券退回后仍标记过期，避免"过期券被复活"
        boolean stillValid = c.getExpireAt() != null && c.getExpireAt().isAfter(LocalDateTime.now());
        userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .eq(UserCoupon::getId, userCouponId)
                .set(UserCoupon::getStatus, stillValid ? UserCoupon.UNUSED : UserCoupon.EXPIRED)
                .set(UserCoupon::getUsedAt, null)
                .set(UserCoupon::getOrderId, null));
    }

    /**
     * 查询单张用户券
     */
    public UserCoupon get(Long userCouponId) {
        return userCouponMapper.selectById(userCouponId);
    }

    private void markExpired(Long id) {
        userCouponMapper.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .eq(UserCoupon::getId, id)
                .eq(UserCoupon::getStatus, UserCoupon.UNUSED)
                .set(UserCoupon::getStatus, UserCoupon.EXPIRED));
    }

    /**
     * 管理员/活动发券：直接给指定用户发一张（配合消息推送）
     */
    @Transactional
    public void grant(Long userId, Long templateId) {
        CouponTemplate t = templateMapper.selectById(templateId);
        if (t == null) {
            throw new BizException(400, "优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        int validDays = t.getValidDays() == null ? 7 : t.getValidDays();

        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setTemplateId(templateId);
        uc.setName(t.getName());
        uc.setType(t.getType());
        uc.setThreshold(t.getThreshold());
        uc.setAmount(t.getAmount());
        uc.setDiscount(t.getDiscount());
        uc.setMaxDiscount(t.getMaxDiscount());
        uc.setStyleScope(t.getStyleScope());
        uc.setStatus(UserCoupon.UNUSED);
        uc.setStartAt(now);
        LocalDateTime expire = now.plusDays(validDays);
        if (t.getEndAt() != null && t.getEndAt().isBefore(expire)) {
            expire = t.getEndAt();
        }
        uc.setExpireAt(expire);
        uc.setCreatedAt(now);
        userCouponMapper.insert(uc);
    }
}