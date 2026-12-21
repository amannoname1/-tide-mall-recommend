package com.tide.product.controller;

import com.tide.common.result.Result;
import com.tide.product.service.ShopService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 店铺接口。
 */
@RestController
@RequestMapping("/api/shop")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;

    /**
     * 店铺列表
     */
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list() {
        return Result.success(shopService.list());
    }

    /**
     * 店铺详情（含店内商品）
     *
     * @param sort 默认按销量；priceAsc / priceDesc / new
     */
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id,
                                              @RequestParam(required = false) String sort) {
        return Result.success(shopService.detail(id, sort));
    }

    /**
     * 按商品查店铺（商品详情页显示店铺卡片）
     */
    @GetMapping("/by-product/{productId}")
    public Result<Map<String, Object>> byProduct(@PathVariable Long productId) {
        return Result.success(shopService.byProduct(productId));
    }
}