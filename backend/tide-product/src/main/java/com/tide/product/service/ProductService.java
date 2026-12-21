package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tide.common.entity.Brand;
import com.tide.common.entity.Product;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.BrandMapper;
import com.tide.product.mapper.ProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品服务
 */
@Service
public class ProductService extends ServiceImpl<ProductMapper, Product> {

    private final BrandMapper brandMapper;

    public ProductService(BrandMapper brandMapper) {
        this.brandMapper = brandMapper;
    }

    /**
     * 分页查询商品（多条件筛选 + 排序）
     */
    public Map<String, Object> page(Integer page, Integer size, String styleTag, Long brandId,
                                    String category, String keyword, BigDecimal minPrice,
                                    BigDecimal maxPrice, String sort) {
        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<>();
        qw.eq(Product::getStatus, 1);
        if (StringUtils.hasText(styleTag)) {
            qw.eq(Product::getStyleTag, styleTag);
        }
        if (brandId != null) {
            qw.eq(Product::getBrandId, brandId);
        }
        if (StringUtils.hasText(category)) {
            qw.eq(Product::getCategory, category);
        }
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(Product::getName, keyword).or().like(Product::getSubtitle, keyword));
        }
        if (minPrice != null) {
            qw.ge(Product::getPrice, minPrice);
        }
        if (maxPrice != null) {
            qw.le(Product::getPrice, maxPrice);
        }
        if ("price_asc".equals(sort)) {
            qw.orderByAsc(Product::getPrice);
        } else if ("price_desc".equals(sort)) {
            qw.orderByDesc(Product::getPrice);
        } else if ("new".equals(sort)) {
            // 新品：按上架时间倒序
            qw.orderByDesc(Product::getCreatedAt);
        } else {
            qw.orderByDesc(Product::getSales);
        }
        Page<Product> pageResult = baseMapper.selectPage(new Page<>(page, size), qw);
        Map<String, Object> result = new HashMap<>();
        result.put("list", pageResult.getRecords());
        result.put("total", pageResult.getTotal());
        return result;
    }

    /**
     * 商品详情（含品牌信息）
     */
    public Map<String, Object> detail(Long id) {
        Product product = baseMapper.selectById(id);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
        Brand brand = brandMapper.selectById(product.getBrandId());
        Map<String, Object> result = new HashMap<>();
        result.put("product", product);
        result.put("brand", brand);
        return result;
    }

    /**
     * 品牌列表
     */
    public List<Brand> brands() {
        return brandMapper.selectList(null);
    }

    /**
     * 热门商品
     */
    public List<Product> hot(Integer limit) {
        return baseMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .eq(Product::getIsHot, 1)
                .orderByDesc(Product::getSales)
                .last("limit " + limit));
    }

    /**
     * 按风格标签推荐商品
     */
    public List<Product> byStyle(String styleTag, Integer limit) {
        return baseMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .eq(Product::getStyleTag, styleTag)
                .orderByDesc(Product::getSales)
                .last("limit " + limit));
    }

    /**
     * 管理员：保存商品（新增/更新）
     */
    public void saveProduct(Product product) {
        if (!StringUtils.hasText(product.getName())) {
            throw new BizException(400, "商品名称不能为空");
        }
        if (product.getId() == null) {
            product.setSales(0);
            product.setStatus(product.getStatus() == null ? 1 : product.getStatus());
            baseMapper.insert(product);
        } else {
            baseMapper.updateById(product);
        }
    }

    /**
     * 管理员：删除商品
     */
    public void removeProduct(Long id) {
        baseMapper.deleteById(id);
    }

    /**
     * 按ID批量查询（供推荐服务使用）
     */
    public List<Product> listByIds(List<Long> ids) {
        return ids.isEmpty() ? List.of() : baseMapper.selectBatchIds(ids);
    }
}
