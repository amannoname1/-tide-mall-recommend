package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.UserFavorite;
import com.tide.order.mapper.FavoriteMapper;
import com.tide.order.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {
    private final FavoriteMapper favoriteMapper;
    private final ProductMapper productMapper;

    /**
     * 添加收藏
     */
    public boolean addFavorite(Long userId, Long productId) {
        // 检查是否已收藏
        Long count = favoriteMapper.selectCount(
            new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getProductId, productId)
        );
        if (count != null && count > 0) {
            return false; // 已收藏
        }
        UserFavorite fav = new UserFavorite();
        fav.setUserId(userId);
        fav.setProductId(productId);
        fav.setCreatedAt(LocalDateTime.now());
        return favoriteMapper.insert(fav) > 0;
    }

    /**
     * 取消收藏
     */
    public boolean removeFavorite(Long userId, Long productId) {
        return favoriteMapper.delete(
            new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getProductId, productId)
        ) > 0;
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorited(Long userId, Long productId) {
        Long count = favoriteMapper.selectCount(
            new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getProductId, productId)
        );
        return count != null && count > 0;
    }

    /**
     * 获取用户收藏的商品列表
     */
    public List<Product> getFavoriteProducts(Long userId) {
        List<UserFavorite> favorites = favoriteMapper.selectList(
            new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .orderByDesc(UserFavorite::getCreatedAt)
        );
        if (favorites.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> productIds = favorites.stream()
            .map(UserFavorite::getProductId)
            .collect(Collectors.toList());
        return productMapper.selectBatchIds(productIds);
    }

    /**
     * 获取用户收藏数量
     */
    public long getFavoriteCount(Long userId) {
        Long count = favoriteMapper.selectCount(
            new LambdaQueryWrapper<UserFavorite>().eq(UserFavorite::getUserId, userId)
        );
        return count != null ? count : 0;
    }
}
