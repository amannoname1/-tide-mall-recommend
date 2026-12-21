package com.tide.recommend.controller;

import com.tide.common.result.Result;
import com.tide.recommend.service.RecommendService;
import com.tide.recommend.vo.RecommendItem;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 推荐接口
 */
@RestController
@RequestMapping("/api/recommend")
public class RecommendController {

    private final RecommendService recommendService;

    public RecommendController(RecommendService recommendService) {
        this.recommendService = recommendService;
    }

    /**
     * 首页个性化推荐（混合推荐）
     */
    @GetMapping("/home")
    public Result<List<RecommendItem>> home(@RequestParam(required = false) Long userId,
                                            @RequestParam(defaultValue = "10") Integer limit) {
        return Result.success(recommendService.homeRecommend(userId, limit));
    }

    @PutMapping("/dismiss/{productId}")
    public Result<Void> dismiss(@RequestHeader("X-User-Id") Long userId, @PathVariable Long productId) {
        recommendService.dismiss(userId, productId);
        return Result.success(null);
    }

    /**
     * 商品详情相似推荐
     */
    @GetMapping("/similar")
    public Result<List<RecommendItem>> similar(@RequestParam Long productId,
                                               @RequestParam(defaultValue = "6") Integer limit) {
        return Result.success(recommendService.similar(productId, limit));
    }

    /**
     * 风格标签推荐
     */
    @GetMapping("/style")
    public Result<List<RecommendItem>> style(@RequestParam String styleTag,
                                             @RequestParam(defaultValue = "10") Integer limit) {
        return Result.success(recommendService.byStyle(styleTag, limit));
    }

    /**
     * 热门推荐
     */
    @GetMapping("/hot")
    public Result<List<RecommendItem>> hot(@RequestParam(defaultValue = "8") Integer limit) {
        return Result.success(recommendService.hot(limit));
    }

    /**
     * 手动触发 ItemCF 离线预计算（管理员维护用，避免只能等凌晨定时任务）
     */
    @PostMapping("/precompute")
    public Result<Map<String, Object>> precompute(
            @RequestParam(defaultValue = "90") Integer daysWindow) {
        return Result.success(recommendService.triggerPrecompute(daysWindow));
    }
}
