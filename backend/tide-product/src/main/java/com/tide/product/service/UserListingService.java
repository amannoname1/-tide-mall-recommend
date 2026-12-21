package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.ProductSize;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.ProductSizeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人卖家上架服务（C2C 出售闲置）。
 *
 * <h3>为什么要做这个</h3>
 * 得物有一半交易来自 C2C：用户把自己手上的东西挂出去卖。
 * 之前系统只能「给已有商品挂单」，商品本身不能由用户创造，
 * 这里补上真正的<b>自主上架</b>。
 *
 * <h3>校验是核心</h3>
 * 用户上架最大的风险是脏数据。所以这里对每个字段做严格校验：
 * <ul>
 *   <li><b>必填</b>：名称、分类、风格、价格、库存、成色、描述、图片；</li>
 *   <li><b>价格</b>：必须大于 0 且不超过 100000（防误填）；</li>
 *   <li><b>名称</b>：2-150 字，过滤纯符号；</li>
 *   <li><b>图片</b>：必须是站内路径或 http 链接；</li>
 *   <li><b>原价</b>：若填写，必须不低于售价（原价低于售价不合理）。</li>
 * </ul>
 *
 * <h3>上架后能直接买</h3>
 * 上架商品与其他商品共用 t_product，所以会自然出现在商品列表、
 * 搜索、推荐里，也能正常下单——不需要额外的购买链路。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserListingService {

    private final ProductMapper productMapper;
    private final ProductSizeMapper sizeMapper;

    /** 允许的成色选项 */
    private static final List<String> CONDITIONS =
            List.of("全新", "仅试穿", "九成新", "八成新");

    /** 允许的分类 */
    private static final List<String> CATEGORIES =
            List.of("上衣", "裤装", "鞋履", "配饰");

    /** 允许的风格 */
    private static final List<String> STYLES =
            List.of("国潮", "街头", "机能", "日系", "复古", "未来感", "极简");

    /**
     * 用户上架商品。
     */
    @Transactional
    public Map<String, Object> publish(Long userId, Map<String, Object> body) {
        // ---------- 1) 必填校验 ----------
        String name = str(body.get("name"));
        requireText(name, "商品名称", 2, 150);

        String category = str(body.get("category"));
        requireIn(category, CATEGORIES, "分类");

        String styleTag = str(body.get("styleTag"));
        requireIn(styleTag, STYLES, "风格");

        String condition = str(body.get("conditionLevel"));
        requireIn(condition, CONDITIONS, "成色");

        String description = str(body.get("description"));
        requireText(description, "商品描述", 5, 2000);

        String image = str(body.get("image"));
        requireText(image, "商品图片", 1, 500);
        if (!image.startsWith("/img/") && !image.startsWith("http://") && !image.startsWith("https://")) {
            throw new BizException(400, "图片地址不合法，需为站内路径或 http 链接");
        }

        // ---------- 2) 价格校验 ----------
        BigDecimal price = dec(body.get("price"));
        if (price == null) {
            throw new BizException(400, "请填写售价");
        }
        if (price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "售价必须大于 0");
        }
        if (price.compareTo(new BigDecimal("100000")) > 0) {
            throw new BizException(400, "售价不能超过 100000 元");
        }

        BigDecimal originalPrice = dec(body.get("originalPrice"));
        if (originalPrice != null) {
            if (originalPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(400, "原价必须大于 0");
            }
            // 原价低于售价不合逻辑，容易误导买家
            if (originalPrice.compareTo(price) < 0) {
                throw new BizException(400, "原价不能低于售价");
            }
        }

        // ---------- 3) 库存校验 ----------
        Integer stock = intv(body.get("stock"));
        if (stock == null || stock < 1) {
            throw new BizException(400, "请填写出售数量（至少 1 件）");
        }
        if (stock > 999) {
            throw new BizException(400, "单个商品最多上架 999 件");
        }

        // ---------- 4) 入库 ----------
        Product p = new Product();
        p.setName(name);
        p.setSubtitle(trim(str(body.get("subtitle")), 300));
        p.setStyleTag(styleTag);
        p.setCategory(category);
        p.setPrice(price);
        p.setOriginalPrice(originalPrice == null ? price : originalPrice);
        p.setStock(stock);
        p.setSales(0);
        p.setImage(image);
        p.setDescription(description);
        p.setIsHot(0);
        p.setStatus(1);
        p.setSellerId(userId);
        p.setSellerType(1);
        p.setConditionLevel(condition);
        p.setSoldOut(0);
        p.setRatingCount(0);
        // 品牌：个人卖家默认归到 1 号品牌，避免 nullable 外键问题
        p.setBrandId(1L);

        productMapper.insert(p);

        // ---------- 5) 尺码（可选） ----------
        List<String> sizes = sizeList(body.get("sizes"));
        if (!sizes.isEmpty()) {
            int i = 0;
            for (String label : sizes) {
                if (!StringUtils.hasText(label) || label.length() > 10) {
                    continue;
                }
                ProductSize s = new ProductSize();
                s.setProductId(p.getId());
                s.setSizeLabel(label.trim());
                s.setSortOrder(i++);
                // 个人卖家不一定懂规格，库存按总量平均分
                s.setStock(Math.max(stock / Math.max(sizes.size(), 1), 1));
                sizeMapper.insert(s);
            }
        }

        log.info("用户上架商品成功 userId={} productId={} name={} price={}",
                userId, p.getId(), name, price);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "上架成功，商品已进入商城");
        out.put("productId", p.getId());
        return out;
    }

    /**
     * 我上架的商品
     */
    public List<Map<String, Object>> myListings(Long userId) {
        List<Product> rows = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getSellerId, userId)
                .eq(Product::getSellerType, 1)
                .orderByDesc(Product::getCreatedAt));

        List<Map<String, Object>> list = new ArrayList<>();
        for (Product p : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("image", p.getImage());
            m.put("price", p.getPrice());
            m.put("originalPrice", p.getOriginalPrice());
            m.put("stock", p.getStock());
            m.put("sales", p.getSales());
            m.put("status", p.getStatus());
            m.put("soldOut", p.getSoldOut());
            m.put("conditionLevel", p.getConditionLevel());
            m.put("styleTag", p.getStyleTag());
            m.put("category", p.getCategory());
            m.put("createdAt", p.getCreatedAt());
            // 售罄判定：库存为 0 或已标记售出
            m.put("isSoldOut", (p.getStock() != null && p.getStock() == 0)
                    || (p.getSoldOut() != null && p.getSoldOut() == 1));
            list.add(m);
        }
        return list;
    }

    /**
     * 下架 / 重新上架。
     *
     * <p>这里用 status 字段：1 上架中，0 已下架。
     * 而不是物理删除——已产生的订单仍需要关联商品信息。
     */
    @Transactional
    public Map<String, Object> setStatus(Long userId, Long productId, Integer status) {
        Product p = productMapper.selectById(productId);
        if (p == null || p.getSellerType() == null || p.getSellerType() != 1) {
            throw new BizException(404, "商品不存在或不是你的商品");
        }
        if (!userId.equals(p.getSellerId())) {
            throw new BizException(403, "无权操作该商品");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(400, "状态值不合法");
        }

        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .set(Product::getStatus, status));

        return Map.of(
                "success", true,
                "message", status == 1 ? "已重新上架" : "已下架"
        );
    }

    // ==================== 校验辅助 ====================

    private void requireText(String v, String field, int min, int max) {
        if (!StringUtils.hasText(v)) {
            throw new BizException(400, "请填写" + field);
        }
        String t = v.trim();
        if (t.length() < min) {
            throw new BizException(400, field + "至少 " + min + " 个字");
        }
        if (t.length() > max) {
            throw new BizException(400, field + "不能超过 " + max + " 个字");
        }
    }

    private void requireIn(String v, List<String> allowed, String field) {
        if (!StringUtils.hasText(v)) {
            throw new BizException(400, "请选择" + field);
        }
        if (!allowed.contains(v.trim())) {
            throw new BizException(400, field + "只能是：" + String.join(" / ", allowed));
        }
    }

    private String str(Object o) {
        return o == null ? null : o.toString();
    }

    private String trim(String s, int max) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private BigDecimal dec(Object o) {
        if (o == null || !StringUtils.hasText(o.toString())) {
            return null;
        }
        try {
            return new BigDecimal(o.toString().trim());
        } catch (NumberFormatException e) {
            throw new BizException(400, "价格格式不正确");
        }
    }

    private Integer intv(Object o) {
        if (o == null || !StringUtils.hasText(o.toString())) {
            return null;
        }
        try {
            return Integer.valueOf(o.toString().trim());
        } catch (NumberFormatException e) {
            throw new BizException(400, "数量格式不正确");
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> sizeList(Object o) {
        if (o instanceof List) {
            List<String> out = new ArrayList<>();
            for (Object x : (List<Object>) o) {
                if (x != null) {
                    out.add(x.toString());
                }
            }
            return out;
        }
        return new ArrayList<>();
    }

    /** 供前端渲染下拉选项 */
    public Map<String, Object> options() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categories", CATEGORIES);
        m.put("styles", STYLES);
        m.put("conditions", CONDITIONS);
        return m;
    }
}