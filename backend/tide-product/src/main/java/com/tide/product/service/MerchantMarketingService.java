package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.CouponTemplate;
import com.tide.common.entity.Product;
import com.tide.common.entity.Shop;
import com.tide.common.entity.ShopActivity;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.CouponTemplateMapper;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.ShopActivityMapper;
import com.tide.product.mapper.ShopMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商家营销服务：发优惠券 + 办限量发售活动。
 *
 * <h3>设计取向：预设套餐 + 有限自定义</h3>
 * 商家不能随意填任意面额，而是从<b>平台预设的若干个券档位</b>里选，
 * 只允许调整"发行数量"和"有效期"。
 *
 * <p>这样做的理由：
 * <ul>
 *   <li><b>防止乱设</b>：如果让商家随便填"满1元减1000元"，整个价格体系会被击穿；</li>
 *   <li><b>保持一致性</b>：用户在各店看到的券档位口径统一，体验不会割裂；</li>
 *   <li><b>可运营</b>：平台想调整营销力度，只改预设套餐即可，不用逐店沟通。</li>
 * </ul>
 * 本质上这是把营销能力"产品化"——给商家足够的自由度，但把边界框住。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantMarketingService {

    private final CouponTemplateMapper templateMapper;
    private final ShopActivityMapper activityMapper;
    private final ShopMapper shopMapper;
    private final ProductMapper productMapper;

    /**
     * 平台预设的券档位。
     * 商家只能在这些档位中选，避免自定义面额导致价格失控。
     */
    public List<Map<String, Object>> couponPresets() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(preset("light", "满99减10", 99, 10, "入门档，适合引流"));
        list.add(preset("standard", "满199减25", 199, 25, "主推档，转化最好"));
        list.add(preset("strong", "满299减45", 299, 45, "强促档，适合清库存"));
        list.add(preset("deep", "满499减90", 499, 90, "大额档，拉高客单价"));
        list.add(preset("percent", "满299打85折", 299, 0, "折扣档，封顶减60"));
        return list;
    }

    private Map<String, Object> preset(String key, String name, Integer threshold, Integer amount, String desc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("name", name);
        m.put("threshold", threshold);
        m.put("amount", amount);
        m.put("desc", desc);
        return m;
    }

    /**
     * 商家发券：从预设档位选一个，只能调整数量与有效天数。
     */
    @Transactional
    public Map<String, Object> issueCoupon(Long ownerId, String presetKey, Integer totalCount,
                                           Integer validDays) {
        Shop shop = requireShop(ownerId);

        Map<String, Object> preset = null;
        for (Map<String, Object> p : couponPresets()) {
            if (p.get("key").equals(presetKey)) {
                preset = p;
                break;
            }
        }
        if (preset == null) {
            throw new BizException(400, "请选择券档位");
        }

        // 有限自定义：数量 1-2000，有效期 1-90 天
        int count = totalCount == null ? 100 : totalCount;
        if (count < 1 || count > 2000) {
            throw new BizException(400, "发行数量需在 1-2000 之间");
        }
        int days = validDays == null ? 30 : validDays;
        if (days < 1 || days > 90) {
            throw new BizException(400, "有效期需在 1-90 天之间");
        }

        int threshold = ((Number) preset.get("threshold")).intValue();
        int amount = ((Number) preset.get("amount")).intValue();
        boolean isPercent = amount == 0;

        CouponTemplate t = new CouponTemplate();
        t.setName(shop.getName() + " · " + preset.get("name"));
        t.setType(isPercent ? 2 : 1);
        t.setThreshold(BigDecimal.valueOf(threshold));
        t.setAmount(BigDecimal.valueOf(amount));
        if (isPercent) {
            t.setDiscount(new BigDecimal("0.85"));
            t.setMaxDiscount(new BigDecimal("60"));
        }
        t.setTotalCount(count);
        t.setIssuedCount(0);
        t.setLimitPerUser(1);
        t.setValidDays(days);
        t.setStartAt(LocalDateTime.now());
        t.setEndAt(LocalDateTime.now().plusDays(days));
        t.setStatus(1);
        t.setDescription("本店专属优惠 · " + preset.get("desc"));
        t.setIssuerType(1);
        t.setShopId(shop.getId());
        templateMapper.insert(t);

        log.info("商家发券 shopId={} templateId={} count={}", shop.getId(), t.getId(), count);

        return Map.of("success", true, "message", "优惠券已发布，用户可在领券中心领取",
                "templateId", t.getId());
    }

    /**
     * 商家查看自己发的券
     */
    public List<Map<String, Object>> myCoupons(Long ownerId) {
        Shop shop = requireShop(ownerId);
        List<CouponTemplate> rows = templateMapper.selectList(new LambdaQueryWrapper<CouponTemplate>()
                .eq(CouponTemplate::getShopId, shop.getId())
                .eq(CouponTemplate::getIssuerType, 1)
                .orderByDesc(CouponTemplate::getCreatedAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (CouponTemplate t : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("type", t.getType());
            m.put("threshold", t.getThreshold());
            m.put("amount", t.getAmount());
            m.put("discount", t.getDiscount());
            m.put("totalCount", t.getTotalCount());
            m.put("issuedCount", t.getIssuedCount());
            m.put("validDays", t.getValidDays());
            m.put("endAt", t.getEndAt());
            m.put("status", t.getStatus());
            // 领取率对商家有参考价值
            int total = t.getTotalCount() == null ? 0 : t.getTotalCount();
            int issued = t.getIssuedCount() == null ? 0 : t.getIssuedCount();
            m.put("claimRate", total > 0 ? Math.round(issued * 1000.0 / total) / 10.0 : 0.0);
            out.add(m);
        }
        return out;
    }

    /**
     * 停用/启用一张自己发的券
     */
    @Transactional
    public Map<String, Object> setCouponStatus(Long ownerId, Long templateId, Integer status) {
        Shop shop = requireShop(ownerId);
        CouponTemplate t = templateMapper.selectById(templateId);
        if (t == null || !shop.getId().equals(t.getShopId())) {
            throw new BizException(403, "无权操作该优惠券");
        }
        templateMapper.update(null, new LambdaUpdateWrapper<CouponTemplate>()
                .eq(CouponTemplate::getId, templateId)
                .set(CouponTemplate::getStatus, status));
        return Map.of("success", true, "message", status == 1 ? "已启用" : "已停用");
    }

    // ==================== 限量发售活动 ====================

    /**
     * 商家发起限量发售。
     *
     * <p>商品必须是本店的，限量数不能超过库存——
     * 否则用户抽中却发不出货，属于严重的体验事故。
     */
    @Transactional
    public Map<String, Object> createActivity(Long ownerId, String title, String description,
                                              Long productId, Integer totalQty,
                                              Integer durationHours) {
        Shop shop = requireShop(ownerId);

        if (!StringUtils.hasText(title) || title.trim().length() < 2) {
            throw new BizException(400, "活动标题至少 2 个字");
        }

        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(400, "商品不存在");
        }
        if (!shop.getId().equals(product.getShopId())) {
            throw new BizException(403, "只能为自家商品办活动");
        }

        int qty = totalQty == null ? 10 : totalQty;
        if (qty < 1 || qty > 500) {
            throw new BizException(400, "限量数量需在 1-500 之间");
        }
        int stock = product.getStock() == null ? 0 : product.getStock();
        if (qty > stock) {
            throw new BizException(400, "限量数量不能超过当前库存（" + stock + " 件）");
        }

        int hours = durationHours == null ? 72 : durationHours;
        if (hours < 1 || hours > 24 * 30) {
            throw new BizException(400, "活动时长需在 1 小时到 30 天之间");
        }

        ShopActivity a = new ShopActivity();
        a.setShopId(shop.getId());
        a.setTitle(title.trim());
        a.setDescription(StringUtils.hasText(description) ? description.trim() : null);
        a.setActType("drop");
        a.setProductId(productId);
        a.setStartAt(LocalDateTime.now());
        a.setEndAt(LocalDateTime.now().plusHours(hours));
        a.setTotalQty(qty);
        a.setJoinedQty(0);
        a.setCover(product.getImage());
        a.setStatus(1);
        activityMapper.insert(a);

        return Map.of("success", true, "message", "限量发售已上线", "activityId", a.getId());
    }

    /**
     * 商家查看自己的活动
     */
    public List<Map<String, Object>> myActivities(Long ownerId) {
        Shop shop = requireShop(ownerId);
        List<ShopActivity> rows = activityMapper.selectList(new LambdaQueryWrapper<ShopActivity>()
                .eq(ShopActivity::getShopId, shop.getId())
                .orderByDesc(ShopActivity::getCreatedAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (ShopActivity a : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("title", a.getTitle());
            m.put("description", a.getDescription());
            m.put("actType", a.getActType());
            m.put("productId", a.getProductId());
            m.put("cover", a.getCover());
            m.put("totalQty", a.getTotalQty());
            m.put("joinedQty", a.getJoinedQty());
            m.put("startAt", a.getStartAt());
            m.put("endAt", a.getEndAt());
            m.put("status", a.getStatus());
            // 是否已过期（时间到了但状态还没改，前端也要能正确显示）
            boolean expired = a.getEndAt() != null && a.getEndAt().isBefore(LocalDateTime.now());
            m.put("expired", expired);
            Product p = productMapper.selectById(a.getProductId());
            if (p != null) {
                m.put("productName", p.getName());
                m.put("productPrice", p.getPrice());
            }
            out.add(m);
        }
        return out;
    }

    /**
     * 结束活动
     */
    @Transactional
    public Map<String, Object> closeActivity(Long ownerId, Long activityId) {
        Shop shop = requireShop(ownerId);
        ShopActivity a = activityMapper.selectById(activityId);
        if (a == null || !shop.getId().equals(a.getShopId())) {
            throw new BizException(403, "无权操作该活动");
        }
        activityMapper.update(null, new LambdaUpdateWrapper<ShopActivity>()
                .eq(ShopActivity::getId, activityId)
                .set(ShopActivity::getStatus, 0));
        return Map.of("success", true, "message", "活动已结束");
    }

    /**
     * 本店可办活动的商品（有库存的）
     */
    public List<Product> myProducts(Long ownerId) {
        Shop shop = requireShop(ownerId);
        return productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, shop.getId())
                .eq(Product::getStatus, 1)
                .gt(Product::getStock, 0)
                .orderByDesc(Product::getSales));
    }

    /**
     * 公共：领券中心展示时按店铺分组的商家券
     */
    public List<CouponTemplate> activeShopCoupons() {
        return templateMapper.selectList(new LambdaQueryWrapper<CouponTemplate>()
                .eq(CouponTemplate::getIssuerType, 1)
                .eq(CouponTemplate::getStatus, 1)
                .and(w -> w.isNull(CouponTemplate::getEndAt)
                        .or().ge(CouponTemplate::getEndAt, LocalDateTime.now()))
                .orderByDesc(CouponTemplate::getCreatedAt));
    }

    // ==================== 管理员：平台券管理 ====================

    /**
     * 平台券档位：比商家券更丰富（含新人券、无门槛券）。
     */
    public List<Map<String, Object>> adminCouponPresets() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(preset("newbie", "新人无门槛减10", 0, 10, "平台拉新，无门槛"));
        list.add(preset("light", "满99减10", 99, 10, "入门档"));
        list.add(preset("standard", "满199减25", 199, 25, "主推档"));
        list.add(preset("strong", "满299减45", 299, 45, "强促档"));
        list.add(preset("deep", "满499减90", 499, 90, "大额档"));
        list.add(preset("percent", "满299打85折", 299, 0, "折扣档，封顶减60"));
        return list;
    }

    /**
     * 管理员发布平台券（issuer_type=0，全场可用）。
     */
    @Transactional
    public Map<String, Object> adminIssueCoupon(String presetKey, String customName,
                                                Integer totalCount, Integer validDays,
                                                Integer limitPerUser) {
        Map<String, Object> preset = null;
        for (Map<String, Object> p : adminCouponPresets()) {
            if (p.get("key").equals(presetKey)) {
                preset = p;
                break;
            }
        }
        if (preset == null) {
            throw new BizException(400, "请选择券档位");
        }

        int count = totalCount == null ? 100 : totalCount;
        if (count < 1 || count > 100000) {
            throw new BizException(400, "发行数量需在 1-100000 之间");
        }
        int days = validDays == null ? 30 : validDays;
        if (days < 1 || days > 365) {
            throw new BizException(400, "有效期需在 1-365 天之间");
        }
        int limit = limitPerUser == null ? 1 : limitPerUser;
        if (limit < 1 || limit > 10) {
            throw new BizException(400, "每人限领需在 1-10 张之间");
        }

        int threshold = ((Number) preset.get("threshold")).intValue();
        int amount = ((Number) preset.get("amount")).intValue();
        boolean isPercent = amount == 0;
        String name = StringUtils.hasText(customName) ? customName.trim() : String.valueOf(preset.get("name"));

        CouponTemplate t = new CouponTemplate();
        t.setName(name);
        t.setType(isPercent ? 2 : 1);
        t.setThreshold(BigDecimal.valueOf(threshold));
        t.setAmount(BigDecimal.valueOf(amount));
        if (isPercent) {
            t.setDiscount(new BigDecimal("0.85"));
            t.setMaxDiscount(new BigDecimal("60"));
        }
        t.setTotalCount(count);
        t.setIssuedCount(0);
        t.setLimitPerUser(limit);
        t.setValidDays(days);
        t.setStartAt(LocalDateTime.now());
        t.setEndAt(LocalDateTime.now().plusDays(days));
        t.setStatus(1);
        t.setDescription("平台券 · " + preset.get("desc"));
        t.setIssuerType(0);
        t.setShopId(null);
        templateMapper.insert(t);

        log.info("管理员发布平台券 templateId={} count={}", t.getId(), count);
        return Map.of("success", true, "message", "平台券已发布", "templateId", t.getId());
    }

    /**
     * 管理员查看全部券（平台券 + 商家券）
     */
    public List<Map<String, Object>> adminCouponList() {
        List<CouponTemplate> rows = templateMapper.selectList(new LambdaQueryWrapper<CouponTemplate>()
                .orderByDesc(CouponTemplate::getCreatedAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (CouponTemplate t : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("type", t.getType());
            m.put("threshold", t.getThreshold());
            m.put("amount", t.getAmount());
            m.put("discount", t.getDiscount());
            m.put("totalCount", t.getTotalCount());
            m.put("issuedCount", t.getIssuedCount());
            m.put("limitPerUser", t.getLimitPerUser());
            m.put("validDays", t.getValidDays());
            m.put("endAt", t.getEndAt());
            m.put("status", t.getStatus());
            m.put("issuerType", t.getIssuerType());
            m.put("shopId", t.getShopId());
            if (t.getShopId() != null) {
                Shop s = shopMapper.selectById(t.getShopId());
                m.put("shopName", s == null ? null : s.getName());
            }
            int total = t.getTotalCount() == null ? 0 : t.getTotalCount();
            int issued = t.getIssuedCount() == null ? 0 : t.getIssuedCount();
            m.put("claimRate", total > 0 ? Math.round(issued * 1000.0 / total) / 10.0 : 0.0);
            out.add(m);
        }
        return out;
    }

    /**
     * 管理员启停任意券
     */
    @Transactional
    public Map<String, Object> adminSetCouponStatus(Long templateId, Integer status) {
        CouponTemplate t = templateMapper.selectById(templateId);
        if (t == null) {
            throw new BizException(404, "优惠券不存在");
        }
        templateMapper.update(null, new LambdaUpdateWrapper<CouponTemplate>()
                .eq(CouponTemplate::getId, templateId)
                .set(CouponTemplate::getStatus, status));
        return Map.of("success", true, "message", status == 1 ? "已启用" : "已停用");
    }
    private Shop requireShop(Long ownerId) {
        if (ownerId == null) {
            throw new BizException(400, "请先登录");
        }
        Shop shop = shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getOwnerId, ownerId)
                .last("LIMIT 1"));
        if (shop == null) {
            throw new BizException(403, "你还不是商家，请先申请开店");
        }
        return shop;
    }
}