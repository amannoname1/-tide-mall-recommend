package com.tide.order.controller;

import com.tide.common.result.Result;
import com.tide.order.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 商品评价接口。
 */
@RestController
@RequestMapping("/api/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /**
     * 发布评价（需登录，且必须基于真实订单）
     */
    @PostMapping("/create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        Long productId = Long.valueOf(body.get("productId").toString());
        Integer rating = Integer.valueOf(body.get("rating").toString());
        String content = body.get("content") == null ? null : body.get("content").toString();
        String images = body.get("images") == null ? null : body.get("images").toString();
        return Result.success(reviewService.create(userId, orderId, productId, rating, content, images));
    }

    /**
     * 商品评价列表（公开接口，未登录也能看）
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> list(@RequestParam Long productId,
                                            @RequestParam(required = false) Integer rating,
                                            @RequestParam(defaultValue = "1") Integer page,
                                            @RequestParam(defaultValue = "10") Integer size,
                                            @RequestParam(required = false) Long userId) {
        return Result.success(reviewService.listByProduct(productId, rating, page, size, userId));
    }

    /**
     * 评分汇总（平均分 / 各星级分布 / 好评率）
     */
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam Long productId) {
        return Result.success(reviewService.summary(productId));
    }

    /**
     * 我的评价
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam Long userId) {
        return Result.success(reviewService.myReviews(userId));
    }

    /**
     * 某订单中已评价的商品ID（前端判断是否显示"去评价"）
     */
    @GetMapping("/reviewed")
    public Result<List<Long>> reviewed(@RequestParam Long userId, @RequestParam Long orderId) {
        return Result.success(reviewService.reviewedProductIds(userId, orderId));
    }

    /**
     * 对评价投票：有用 / 没用。
     *
     * <p>再点同一个是取消，点另一个是切换；一人一票。
     *
     * @param body { reviewId, userId, vote }，vote: 1 有用 / -1 没用
     */
    @PostMapping("/vote")
    public Result<Map<String, Object>> vote(@RequestBody Map<String, Object> body) {
        Long reviewId = Long.valueOf(body.get("reviewId").toString());
        Long userId = Long.valueOf(body.get("userId").toString());
        int vote = Integer.parseInt(body.get("vote").toString());
        return Result.success(reviewService.vote(reviewId, userId, vote));
    }

    /**
     * 管理员回复
     */
    @PostMapping("/reply")
    public Result<Map<String, Object>> reply(@RequestBody Map<String, Object> body) {
        Long reviewId = Long.valueOf(body.get("reviewId").toString());
        String reply = body.get("reply") == null ? null : body.get("reply").toString();
        return Result.success(reviewService.reply(reviewId, reply));
    }
    /**
     * 检查当前用户能否评价该商品（商品详情页「写评价」入口用）
     */
    @GetMapping("/check")
    public Result<Map<String, Object>> check(@RequestParam(required = false) Long userId,
                                             @RequestParam Long productId) {
        return Result.success(reviewService.checkEligibility(userId, productId));
    }

    /**
     * 检查评价内容是否文明（前端即时提示用）
     */
    @PostMapping("/check-content")
    public Result<Map<String, Object>> checkContent(@RequestBody Map<String, Object> body) {
        String content = body.get("content") == null ? null : body.get("content").toString();
        return Result.success(reviewService.checkContent(content));
    }}
