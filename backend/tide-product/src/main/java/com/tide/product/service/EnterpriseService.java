package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Enterprise;
import com.tide.common.entity.IdleAudit;
import com.tide.common.entity.Product;
import com.tide.common.entity.Shop;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.EnterpriseMapper;
import com.tide.product.mapper.IdleAuditMapper;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.ShopMapper;
import com.tide.product.mapper.UserMapper;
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
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 企业（品牌方）业务。
 *
 * <p>核心是两条线：
 * <ol>
 *   <li><b>官方商品管理</b>：企业发布、删除、上下架自己的商品；</li>
 *   <li><b>个人闲置审核</b>：个人卖家提交闲置物品，企业审核，
 *       通过后自动上架成商品 —— 这是平台信任体系的关键一环。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseService {

    private final EnterpriseMapper enterpriseMapper;
    private final IdleAuditMapper idleAuditMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final ShopMapper shopMapper;

    /** 允许的成色档位，防止乱填 */
    private static final List<String> CONDITIONS =
            List.of("全新", "九五新", "九成新", "八成新", "七成新", "六成新");

    // ============================================================
    // 企业信息
    // ============================================================

    /**
     * 企业列表（供个人卖家选择提交给哪家）
     */
    public List<Map<String, Object>> list() {
        List<Enterprise> rows = enterpriseMapper.selectList(
                new LambdaQueryWrapper<Enterprise>()
                        .eq(Enterprise::getStatus, 1)
                        .orderByAsc(Enterprise::getId));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Enterprise e : rows) {
            Map<String, Object> m = toMap(e);
            // 统计数据：官方商品数 / 待审核闲置数
            Long productCount = productMapper.selectCount(
                    new LambdaQueryWrapper<Product>()
                            .eq(Product::getEnterpriseId, e.getId())
                            .eq(Product::getStatus, 1));
            Long pendingCount = idleAuditMapper.selectCount(
                    new LambdaQueryWrapper<IdleAudit>()
                            .eq(IdleAudit::getEnterpriseId, e.getId())
                            .eq(IdleAudit::getStatus, 0));
            m.put("productCount", productCount);
            m.put("pendingCount", pendingCount);
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> detail(Long id) {
        Enterprise e = enterpriseMapper.selectById(id);
        if (e == null) {
            throw new BizException(404, "企业不存在");
        }
        return toMap(e);
    }

    /**
     * 当前登录企业账号对应的企业
     */
    public Enterprise requireEnterprise(Long userId) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw new BizException(401, "请先登录");
        }
        if (u.getRole() == null || u.getRole() != 3 || u.getEnterpriseId() == null) {
            throw new BizException(403, "仅企业账号可操作");
        }
        Enterprise e = enterpriseMapper.selectById(u.getEnterpriseId());
        if (e == null) {
            throw new BizException(404, "企业信息不存在");
        }
        return e;
    }

    private Map<String, Object> toMap(Enterprise e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("name", e.getName());
        m.put("shortName", e.getShortName());
        m.put("logo", e.getLogo());
        m.put("brandTag", e.getBrandTag());
        m.put("description", e.getDescription());
        m.put("mainCategory", e.getMainCategory());
        m.put("verifyEnabled", e.getVerifyEnabled());
        m.put("status", e.getStatus());
        return m;
    }

    // ============================================================
    // 个人闲置：提交
    // ============================================================

    /**
     * 个人卖家提交闲置物品，等待企业审核。
     *
     * @param enterpriseId 提交给哪家企业审核
     */
    @Transactional
    public Map<String, Object> submitIdle(Long userId, Long enterpriseId, String title,
                                          String category, String brandName, String styleTag,
                                          String conditionLevel, BigDecimal price,
                                          Integer quantity, String images, String description) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw new BizException(401, "请先登录");
        }
        // 企业账号自己不走闲置流程
        if (u.getRole() != null && u.getRole() == 3) {
            throw new BizException(400, "企业账号请直接在「我的商品」发布官方商品");
        }

        Enterprise ent = enterpriseMapper.selectById(enterpriseId);
        if (ent == null) {
            throw new BizException(404, "企业不存在");
        }
        if (ent.getVerifyEnabled() == null || ent.getVerifyEnabled() != 1) {
            throw new BizException(400, "该企业暂未开通闲置审核业务");
        }

        // ---- 校验 ----
        if (!StringUtils.hasText(title) || title.trim().length() < 2) {
            throw new BizException(400, "物品名称至少 2 个字");
        }
        if (title.trim().length() > 100) {
            throw new BizException(400, "物品名称不能超过 100 个字");
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "请填写有效的售价");
        }
        if (price.compareTo(new BigDecimal("1000000")) > 0) {
            throw new BizException(400, "售价过高，请确认后再提交");
        }
        String cond = StringUtils.hasText(conditionLevel) ? conditionLevel.trim() : "九成新";
        if (!CONDITIONS.contains(cond)) {
            throw new BizException(400, "成色请从：" + String.join(" / ", CONDITIONS) + " 中选择");
        }
        int qty = quantity == null ? 1 : quantity;
        if (qty < 1 || qty > 99) {
            throw new BizException(400, "数量需在 1-99 之间");
        }
        if (!StringUtils.hasText(images)) {
            throw new BizException(400, "请至少上传一张物品照片");
        }

        // 同一用户对同一物品名不能重复提交待审核
        Long dup = idleAuditMapper.selectCount(new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getUserId, userId)
                .eq(IdleAudit::getStatus, 0)
                .eq(IdleAudit::getTitle, title.trim()));
        if (dup != null && dup > 0) {
            throw new BizException(400, "你已提交过同名物品，请等待审核结果");
        }

        IdleAudit a = new IdleAudit();
        a.setUserId(userId);
        a.setEnterpriseId(enterpriseId);
        a.setTitle(title.trim());
        a.setCategory(trim(category, 20));
        a.setBrandName(trim(brandName, 50));
        a.setStyleTag(trim(styleTag, 20));
        a.setConditionLevel(cond);
        a.setPrice(price);
        a.setQuantity(qty);
        a.setImages(images.trim());
        a.setDescription(trim(description, 1000));
        a.setStatus(0);
        idleAuditMapper.insert(a);

        log.info("个人闲置提交 auditId={} userId={} enterpriseId={}", a.getId(), userId, enterpriseId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "已提交给「" + ent.getName() + "」，等待审核");
        out.put("auditId", a.getId());
        return out;
    }

    /**
     * 个人查看自己提交的闲置（含审核状态）
     */
    public List<Map<String, Object>> myIdleList(Long userId) {
        List<IdleAudit> rows = idleAuditMapper.selectList(
                new LambdaQueryWrapper<IdleAudit>()
                        .eq(IdleAudit::getUserId, userId)
                        .orderByDesc(IdleAudit::getCreatedAt));

        return rows.stream().map(a -> {
            Map<String, Object> m = auditToMap(a);
            Enterprise e = enterpriseMapper.selectById(a.getEnterpriseId());
            m.put("enterpriseName", e == null ? null : e.getName());
            m.put("enterpriseLogo", e == null ? null : e.getLogo());
            return m;
        }).collect(Collectors.toList());
    }

    /**
     * 个人撤回待审核的提交
     */
    @Transactional
    public Map<String, Object> withdrawIdle(Long userId, Long auditId) {
        IdleAudit a = idleAuditMapper.selectById(auditId);
        if (a == null) {
            throw new BizException(404, "记录不存在");
        }
        if (!Objects.equals(a.getUserId(), userId)) {
            throw new BizException(403, "只能撤回自己的提交");
        }
        int changed = idleAuditMapper.update(null, new LambdaUpdateWrapper<IdleAudit>()
                .eq(IdleAudit::getId, auditId).eq(IdleAudit::getStatus, 0)
                .isNull(IdleAudit::getReceivedAt).set(IdleAudit::getStatus, 3));
        if (changed != 1) {
            throw new BizException(409, "仅在企业收到实物前可以撤回");
        }
        return Map.of("success", true, "message", "已撤回");
    }

    // ============================================================
    // 企业：审核个人闲置
    // ============================================================

    /**
     * 企业查看待审/全部闲置
     */
    public List<Map<String, Object>> enterpriseIdleList(Long enterpriseOwnerId, Integer status) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);

        LambdaQueryWrapper<IdleAudit> w = new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getEnterpriseId, ent.getId())
                .orderByDesc(IdleAudit::getCreatedAt);
        if (status != null) {
            w.eq(IdleAudit::getStatus, status);
        }

        List<IdleAudit> rows = idleAuditMapper.selectList(w);

        return rows.stream().map(a -> {
            Map<String, Object> m = auditToMap(a);
            User u = userMapper.selectById(a.getUserId());
            if (u != null) {
                m.put("sellerNickname", u.getNickname() == null ? u.getUsername() : u.getNickname());
                m.put("sellerUsername", u.getUsername());
                m.put("sellerPhone", u.getPhone());
            }
            return m;
        }).collect(Collectors.toList());
    }

    /**
     * 企业审核个人闲置。
     *
     * <p>通过时会真正创建商品并上架：
     * <ul>
     *   <li>商品归属该企业，sourceType=1 标记为"个人闲置"；</li>
     *   <li>sellerId 记录原卖家，方便后续结算和归属；</li>
     *   <li>成色写入 conditionLevel，前端会展示"九成新"等标签。</li>
     * </ul>
     *
     * @param pass   是否通过
     * @param remark 审核意见（驳回时必填）
     */
    @Transactional
    public Map<String, Object> auditIdle(Long enterpriseOwnerId, Long auditId,
                                         boolean pass, String remark) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);

        IdleAudit a = idleAuditMapper.selectOne(new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getId, auditId).last("FOR UPDATE"));
        if (a == null) {
            throw new BizException(404, "审核记录不存在");
        }
        if (!Objects.equals(a.getEnterpriseId(), ent.getId())) {
            throw new BizException(403, "该物品不属于你所在企业受理");
        }
        if (a.getStatus() == null || a.getStatus() != 0) {
            throw new BizException(400, "该物品已审核过，不能重复操作");
        }
        if (a.getReceivedAt() == null) {
            throw new BizException(400, "请先确认收到待查验的实物");
        }

        LocalDateTime now = LocalDateTime.now();

        if (!pass) {
            String reason = StringUtils.hasText(remark) ? remark.trim() : "不符合平台上架标准";
            if (reason.length() > 300) {
                reason = reason.substring(0, 300);
            }
            idleAuditMapper.update(null, new LambdaUpdateWrapper<IdleAudit>()
                    .eq(IdleAudit::getId, auditId)
                    .set(IdleAudit::getStatus, 2)
                    .set(IdleAudit::getAuditRemark, reason)
                    .set(IdleAudit::getAuditedBy, enterpriseOwnerId)
                    .set(IdleAudit::getAuditedAt, now));

            log.info("闲置驳回 auditId={} reason={}", auditId, reason);
            return Map.of("success", true, "message", "已驳回");
        }

        // ---- 通过：创建商品上架 ----
        Product p = new Product();
        p.setName(a.getTitle());
        p.setSubtitle(a.getConditionLevel() + " · 个人闲置");
        p.setStyleTag(StringUtils.hasText(a.getStyleTag()) ? a.getStyleTag() : "复古");
        p.setCategory(StringUtils.hasText(a.getCategory()) ? a.getCategory() : ent.getMainCategory());
        p.setPrice(a.getPrice());
        p.setOriginalPrice(a.getPrice());
        p.setStock(a.getQuantity() == null ? 1 : a.getQuantity());
        p.setSales(0);
        p.setImage(firstImage(a.getImages()));

        StringBuilder desc = new StringBuilder();
        desc.append("【个人闲置 · 经").append(ent.getName()).append("审核】");
        desc.append("成色：").append(a.getConditionLevel()).append("。");
        if (StringUtils.hasText(a.getBrandName())) {
            desc.append("品牌：").append(a.getBrandName()).append("。");
        }
        if (StringUtils.hasText(a.getDescription())) {
            desc.append(a.getDescription());
        }
        p.setDescription(desc.toString());

        p.setIsHot(0);
        p.setStatus(1);
        // sellerType 1 = 个人卖家
        p.setSellerType(1);
        p.setSellerId(a.getUserId());
        p.setEnterpriseId(ent.getId());
        p.setSourceType(1);
        p.setConditionLevel(a.getConditionLevel());
        p.setRatingAvg(new BigDecimal("5.00"));
        p.setRatingCount(0);
        p.setCreatedAt(now);

        // 挂到该企业下属店铺，方便店铺页聚合展示
        Shop shop = shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getEnterpriseId, ent.getId())
                .last("LIMIT 1"));
        if (shop != null) {
            p.setShopId(shop.getId());
        }

        productMapper.insert(p);

        idleAuditMapper.update(null, new LambdaUpdateWrapper<IdleAudit>()
                .eq(IdleAudit::getId, auditId)
                .set(IdleAudit::getStatus, 1)
                .set(IdleAudit::getAuditRemark, StringUtils.hasText(remark) ? remark.trim() : "审核通过")
                .set(IdleAudit::getAuditedBy, enterpriseOwnerId)
                .set(IdleAudit::getAuditedAt, now)
                .set(IdleAudit::getProductId, p.getId()));

        // 更新店铺商品数
        if (shop != null) {
            Long cnt = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                    .eq(Product::getShopId, shop.getId())
                    .eq(Product::getStatus, 1));
            shopMapper.update(null, new LambdaUpdateWrapper<Shop>()
                    .eq(Shop::getId, shop.getId())
                    .set(Shop::getProductCount, cnt));
        }

        log.info("闲置通过 auditId={} 生成商品 productId={}", auditId, p.getId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "已通过并上架");
        out.put("productId", p.getId());
        return out;
    }

    @Transactional
    public Map<String, Object> idleFulfilment(Long ownerId, Long auditId, String returnTracking) {
        Enterprise enterprise = requireEnterprise(ownerId);
        var update = new LambdaUpdateWrapper<IdleAudit>().eq(IdleAudit::getId, auditId)
                .eq(IdleAudit::getEnterpriseId, enterprise.getId());
        if (returnTracking == null) {
            update.eq(IdleAudit::getStatus, 0).isNull(IdleAudit::getReceivedAt)
                    .set(IdleAudit::getReceivedAt, LocalDateTime.now());
        } else {
            String tracking = returnTracking.trim();
            if (tracking.isEmpty() || tracking.length() > 80) {
                throw new BizException(400, "请输入有效的退回运单号");
            }
            update.eq(IdleAudit::getStatus, 2).isNotNull(IdleAudit::getReceivedAt)
                    .isNull(IdleAudit::getReturnedAt).set(IdleAudit::getReturnedAt, LocalDateTime.now())
                    .set(IdleAudit::getReturnTracking, tracking);
        }
        if (idleAuditMapper.update(null, update) != 1) {
            throw new BizException(409, "该记录当前不可操作，请刷新列表");
        }
        return Map.of("success", true);
    }

    private Map<String, Object> auditToMap(IdleAudit a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("userId", a.getUserId());
        m.put("enterpriseId", a.getEnterpriseId());
        m.put("title", a.getTitle());
        m.put("category", a.getCategory());
        m.put("brandName", a.getBrandName());
        m.put("styleTag", a.getStyleTag());
        m.put("conditionLevel", a.getConditionLevel());
        m.put("price", a.getPrice());
        m.put("quantity", a.getQuantity());
        m.put("images", a.getImages());
        m.put("image", firstImage(a.getImages()));
        m.put("description", a.getDescription());
        m.put("status", a.getStatus());
        m.put("auditRemark", a.getAuditRemark());
        m.put("auditedAt", a.getAuditedAt());
        m.put("receivedAt", a.getReceivedAt());
        m.put("returnedAt", a.getReturnedAt());
        m.put("returnTracking", a.getReturnTracking());
        m.put("productId", a.getProductId());
        m.put("createdAt", a.getCreatedAt());
        return m;
    }

    /** "a.jpg,b.jpg" -> "a.jpg" */
    private String firstImage(String images) {
        if (!StringUtils.hasText(images)) {
            return null;
        }
        String[] arr = images.split(",");
        for (String s : arr) {
            if (StringUtils.hasText(s)) {
                return s.trim();
            }
        }
        return null;
    }

    private String trim(String s, int max) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    // ============================================================
    // 企业：官方商品管理
    // ============================================================

    /**
     * 企业发布官方商品
     */
    @Transactional
    public Map<String, Object> createProduct(Long enterpriseOwnerId, String name, String subtitle,
                                             String category, String styleTag, BigDecimal price,
                                             BigDecimal originalPrice, Integer stock,
                                             String image, String description) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);

        if (!StringUtils.hasText(name) || name.trim().length() < 2) {
            throw new BizException(400, "商品名称至少 2 个字");
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "请填写有效价格");
        }
        if (!StringUtils.hasText(image)) {
            throw new BizException(400, "请上传商品图片");
        }
        int qty = stock == null ? 0 : stock;
        if (qty < 0) {
            throw new BizException(400, "库存不能为负数");
        }

        Product p = new Product();
        p.setName(name.trim());
        p.setSubtitle(trim(subtitle, 100));
        p.setCategory(StringUtils.hasText(category) ? category.trim() : ent.getMainCategory());
        p.setStyleTag(StringUtils.hasText(styleTag) ? styleTag.trim() : "复古");
        p.setPrice(price);
        p.setOriginalPrice(originalPrice == null ? price : originalPrice);
        p.setStock(qty);
        p.setSales(0);
        p.setImage(image.trim());
        p.setDescription(trim(description, 1000));
        p.setIsHot(0);
        p.setStatus(1);
        p.setSellerType(0);
        p.setEnterpriseId(ent.getId());
        p.setSourceType(0);
        p.setRatingAvg(new BigDecimal("4.80"));
        p.setRatingCount(0);
        p.setCreatedAt(LocalDateTime.now());

        Shop shop = shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getEnterpriseId, ent.getId())
                .last("LIMIT 1"));
        if (shop != null) {
            p.setShopId(shop.getId());
        }

        productMapper.insert(p);

        log.info("企业发布商品 enterprise={} productId={}", ent.getName(), p.getId());
        return Map.of("success", true, "message", "商品已发布", "productId", p.getId());
    }

    /**
     * 企业查看自己的商品
     */
    public List<Map<String, Object>> myProducts(Long enterpriseOwnerId) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);

        List<Product> rows = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getEnterpriseId, ent.getId())
                .orderByDesc(Product::getCreatedAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Product p : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("subtitle", p.getSubtitle());
            m.put("image", p.getImage());
            m.put("price", p.getPrice());
            m.put("originalPrice", p.getOriginalPrice());
            m.put("stock", p.getStock());
            m.put("sales", p.getSales());
            m.put("category", p.getCategory());
            m.put("styleTag", p.getStyleTag());
            m.put("status", p.getStatus());
            m.put("sourceType", p.getSourceType());
            m.put("conditionLevel", p.getConditionLevel());
            m.put("createdAt", p.getCreatedAt());
            out.add(m);
        }
        return out;
    }

    /**
     * 企业删除商品（软删除，保留订单关联）
     */
    @Transactional
    public Map<String, Object> deleteProduct(Long enterpriseOwnerId, Long productId) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);
        Product p = requireOwnProduct(ent, productId);

        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, p.getId())
                .set(Product::getStatus, 0));

        refreshShopCount(p.getShopId());
        log.info("企业下架商品 enterprise={} productId={}", ent.getName(), productId);
        return Map.of("success", true, "message", "商品已下架");
    }

    /**
     * 企业上架/下架切换
     */
    @Transactional
    public Map<String, Object> setProductStatus(Long enterpriseOwnerId, Long productId, Integer status) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);
        Product p = requireOwnProduct(ent, productId);

        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(400, "状态值不合法");
        }
        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .set(Product::getStatus, status));

        refreshShopCount(p.getShopId());
        return Map.of("success", true, "message", status == 1 ? "已上架" : "已下架");
    }

    private Product requireOwnProduct(Enterprise ent, Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new BizException(404, "商品不存在");
        }
        if (!Objects.equals(p.getEnterpriseId(), ent.getId())) {
            throw new BizException(403, "只能管理自己企业的商品");
        }
        return p;
    }

    private void refreshShopCount(Long shopId) {
        if (shopId == null) {
            return;
        }
        Long cnt = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, shopId)
                .eq(Product::getStatus, 1));
        shopMapper.update(null, new LambdaUpdateWrapper<Shop>()
                .eq(Shop::getId, shopId)
                .set(Shop::getProductCount, cnt));
    }

    /**
     * 企业概览统计
     */
    public Map<String, Object> stats(Long enterpriseOwnerId) {
        Enterprise ent = requireEnterprise(enterpriseOwnerId);

        Long total = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getEnterpriseId, ent.getId()));
        Long onSale = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getEnterpriseId, ent.getId())
                .eq(Product::getStatus, 1));
        Long pending = idleAuditMapper.selectCount(new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getEnterpriseId, ent.getId())
                .eq(IdleAudit::getStatus, 0));
        Long passed = idleAuditMapper.selectCount(new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getEnterpriseId, ent.getId())
                .eq(IdleAudit::getStatus, 1));
        Long rejected = idleAuditMapper.selectCount(new LambdaQueryWrapper<IdleAudit>()
                .eq(IdleAudit::getEnterpriseId, ent.getId())
                .eq(IdleAudit::getStatus, 2));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enterpriseName", ent.getName());
        m.put("logo", ent.getLogo());
        m.put("productTotal", total);
        m.put("productOnSale", onSale);
        m.put("idlePending", pending);
        m.put("idlePassed", passed);
        m.put("idleRejected", rejected);
        return m;
    }
}
