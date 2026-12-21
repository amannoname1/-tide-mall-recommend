package com.tide.order.controller;

import com.tide.common.result.Result;
import com.tide.order.service.CouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 优惠券接口。
 */
@RestController
@RequestMapping("/api/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    /**
     * 领券中心：可领的券列表
     */
    @GetMapping("/center")
    public Result<List<Map<String, Object>>> center(@RequestParam(required = false) Long userId) {
        return Result.success(couponService.center(userId));
    }

    /**
     * 领取优惠券
     */
    @PostMapping("/claim")
    public Result<Map<String, Object>> claim(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long templateId = Long.valueOf(body.get("templateId").toString());
        return Result.success(couponService.claim(userId, templateId));
    }

    /**
     * 我的券包
     *
     * @param status 0未使用 1已使用 2已过期，为空查全部
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam Long userId,
                                                @RequestParam(required = false) Integer status) {
        return Result.success(couponService.myCoupons(userId, status));
    }

    /**
     * 结算时可用券（带"能减多少"）
     *
     * @param orderAmount 优惠前金额
     * @param styleTags   订单涉及风格，逗号分隔
     */
    @GetMapping("/available")
    public Result<List<Map<String, Object>>> available(@RequestParam Long userId,
                                                       @RequestParam BigDecimal orderAmount,
                                                       @RequestParam(required = false) String styleTags) {
        List<String> tags = styleTags == null || styleTags.isBlank()
                ? List.of() : List.of(styleTags.split(","));
        return Result.success(couponService.availableFor(userId, orderAmount, tags));
    }

    /**
     * 管理员发券
     */
    @PostMapping("/grant")
    public Result<Map<String, Object>> grant(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long templateId = Long.valueOf(body.get("templateId").toString());
        couponService.grant(userId, templateId);
        return Result.success(Map.of("success", true, "message", "发放成功"));
    }
}