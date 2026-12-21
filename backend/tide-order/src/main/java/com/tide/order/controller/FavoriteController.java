package com.tide.order.controller;

import com.tide.common.entity.Product;
import com.tide.common.result.Result;
import com.tide.order.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/favorite")
@RequiredArgsConstructor
public class FavoriteController {
    private final FavoriteService favoriteService;

    /**
     * 添加收藏
     */
    @PostMapping("/add")
    public Result<Boolean> add(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long productId = Long.valueOf(body.get("productId").toString());
        return Result.success(favoriteService.addFavorite(userId, productId));
    }

    /**
     * 取消收藏
     */
    @DeleteMapping("/remove")
    public Result<Boolean> remove(@RequestParam Long userId, @RequestParam Long productId) {
        return Result.success(favoriteService.removeFavorite(userId, productId));
    }

    /**
     * 检查是否已收藏
     */
    @GetMapping("/check")
    public Result<Boolean> check(@RequestParam Long userId, @RequestParam Long productId) {
        return Result.success(favoriteService.isFavorited(userId, productId));
    }

    /**
     * 获取收藏商品列表
     */
    @GetMapping("/list")
    public Result<List<Product>> list(@RequestParam Long userId) {
        return Result.success(favoriteService.getFavoriteProducts(userId));
    }

    /**
     * 获取收藏数量
     */
    @GetMapping("/count")
    public Result<Long> count(@RequestParam Long userId) {
        return Result.success(favoriteService.getFavoriteCount(userId));
    }
}
