package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.Shop;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.ShopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 店铺服务。
 *
 * <h3>为什么要做店铺</h3>
 * 之前商品只是"孤立的商品"，用户看到一件衣服无法了解"这是谁卖的、还有什么好东西"。
 * 得物/淘宝的核心体验之一就是<b>点进商家看全店</b>——
 * 这既提升转化（同店凑单），也让商家有经营阵地。
 *
 * <h3>店铺数据是实时算的</h3>
 * 商品数、评分、销量都不存冗余字段而是按需聚合，
 * 因为个人卖家随时上下架，冗余字段很容易和实际不一致。
 */
@Service
@RequiredArgsConstructor
public class ShopService {

    private final ShopMapper shopMapper;
    private final ProductMapper productMapper;

    /**
     * 店铺列表
     */
    public List<Map<String, Object>> list() {
        List<Shop> shops = shopMapper.selectList(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getStatus, 1)
                .orderByAsc(Shop::getShopType)
                .orderByDesc(Shop::getFollowerCount));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Shop s : shops) {
            out.add(toVO(s, false));
        }
        return out;
    }

    /**
     * 店铺详情（含商品列表）
     */
    public Map<String, Object> detail(Long shopId, String sort) {
        Shop shop = shopMapper.selectById(shopId);
        if (shop == null || shop.getStatus() == null || shop.getStatus() != 1) {
            throw new BizException(404, "店铺不存在");
        }

        Map<String, Object> out = toVO(shop, true);

        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, shopId)
                .eq(Product::getStatus, 1);

        // 排序：默认按销量；也支持价格升降
        if ("priceAsc".equals(sort)) {
            qw.orderByAsc(Product::getPrice);
        } else if ("priceDesc".equals(sort)) {
            qw.orderByDesc(Product::getPrice);
        } else if ("new".equals(sort)) {
            qw.orderByDesc(Product::getCreatedAt);
        } else {
            qw.orderByDesc(Product::getSales);
        }

        List<Product> products = productMapper.selectList(qw);
        out.put("products", products);
        out.put("productCount", products.size());

        // 店铺汇总指标：总销量、平均评分
        int totalSales = 0;
        for (Product p : products) {
            totalSales += p.getSales() == null ? 0 : p.getSales();
        }
        out.put("totalSales", totalSales);

        return out;
    }

    /**
     * 按商品反查店铺（商品详情页要显示"店铺"入口）
     */
    public Map<String, Object> byProduct(Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null || p.getShopId() == null) {
            return null;
        }
        Shop shop = shopMapper.selectById(p.getShopId());
        if (shop == null) {
            return null;
        }
        return toVO(shop, false);
    }

    private Map<String, Object> toVO(Shop s, boolean withDetail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("logo", s.getLogo());
        m.put("description", s.getDescription());
        m.put("shopType", s.getShopType());
        m.put("followerCount", s.getFollowerCount());
        m.put("foundedYear", s.getFoundedYear());
        m.put("location", s.getLocation());

        if (withDetail) {
            m.put("banner", s.getBanner());
        }

        // 实时统计：商品数与真实评分
        Long cnt = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, s.getId())
                .eq(Product::getStatus, 1));
        m.put("productCount", cnt == null ? 0 : cnt);

        // 店铺评分 = 店内所有商品评分的加权平均
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, s.getId())
                .eq(Product::getStatus, 1));
        double sum = 0;
        int weight = 0;
        for (Product p : products) {
            if (p.getRatingAvg() != null && p.getRatingCount() != null && p.getRatingCount() > 0) {
                sum += p.getRatingAvg().doubleValue() * p.getRatingCount();
                weight += p.getRatingCount();
            }
        }
        BigDecimal avg = weight > 0
                ? BigDecimal.valueOf(sum / weight).setScale(2, RoundingMode.HALF_UP)
                : s.getRatingAvg();
        m.put("ratingAvg", avg);

        return m;
    }
}