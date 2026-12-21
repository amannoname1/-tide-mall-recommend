package com.tide.product.controller;

import com.tide.common.entity.Product;
import com.tide.common.result.Result;
import com.tide.product.service.MerchantMarketingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 商家营销接口：发券 + 限量发售。
 *
 * <p>这些接口只对"店铺店主"开放，服务层会校验当前用户是否拥有店铺。
 */
@RestController
@RequestMapping("/api/merchant")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantMarketingService marketingService;

    /**
     * 平台预设的券档位（商家从中选）
     */
    @GetMapping("/coupon-presets")
    public Result<List<Map<String, Object>>> presets() {
        return Result.success(marketingService.couponPresets());
    }

    /**
     * 发券
     */
    @PostMapping("/coupon/issue")
    public Result<Map<String, Object>> issue(@RequestBody Map<String, Object> body) {
        Long ownerId = Long.valueOf(body.get("ownerId").toString());
        String presetKey = str(body, "presetKey");
        Integer totalCount = intv(body, "totalCount");
        Integer validDays = intv(body, "validDays");
        return Result.success(marketingService.issueCoupon(ownerId, presetKey, totalCount, validDays));
    }

    /**
     * 我发的券
     */
    @GetMapping("/coupon/my")
    public Result<List<Map<String, Object>>> myCoupons(@RequestParam Long ownerId) {
        return Result.success(marketingService.myCoupons(ownerId));
    }

    /**
     * 启停券
     */
    @PostMapping("/coupon/status")
    public Result<Map<String, Object>> couponStatus(@RequestBody Map<String, Object> body) {
        Long ownerId = Long.valueOf(body.get("ownerId").toString());
        Long templateId = Long.valueOf(body.get("templateId").toString());
        Integer status = Integer.valueOf(body.get("status").toString());
        return Result.success(marketingService.setCouponStatus(ownerId, templateId, status));
    }

    /**
     * 我店可办活动的商品
     */
    @GetMapping("/products")
    public Result<List<Product>> myProducts(@RequestParam Long ownerId) {
        return Result.success(marketingService.myProducts(ownerId));
    }

    /**
     * 发起限量发售
     */
    @PostMapping("/activity/create")
    public Result<Map<String, Object>> createActivity(@RequestBody Map<String, Object> body) {
        Long ownerId = Long.valueOf(body.get("ownerId").toString());
        String title = str(body, "title");
        String description = str(body, "description");
        Long productId = body.get("productId") == null
                ? null : Long.valueOf(body.get("productId").toString());
        Integer totalQty = intv(body, "totalQty");
        Integer durationHours = intv(body, "durationHours");
        return Result.success(marketingService.createActivity(
                ownerId, title, description, productId, totalQty, durationHours));
    }

    /**
     * 我的活动
     */
    @GetMapping("/activity/my")
    public Result<List<Map<String, Object>>> myActivities(@RequestParam Long ownerId) {
        return Result.success(marketingService.myActivities(ownerId));
    }

    /**
     * 结束活动
     */
    @PostMapping("/activity/close")
    public Result<Map<String, Object>> closeActivity(@RequestBody Map<String, Object> body) {
        Long ownerId = Long.valueOf(body.get("ownerId").toString());
        Long activityId = Long.valueOf(body.get("activityId").toString());
        return Result.success(marketingService.closeActivity(ownerId, activityId));
    }

    // ==================== 管理员：平台券管理 ====================

    /**
     * 平台券档位
     */
    @GetMapping("/admin/coupon-presets")
    public Result<List<Map<String, Object>>> adminPresets() {
        return Result.success(marketingService.adminCouponPresets());
    }

    /**
     * 发布平台券
     */
    @PostMapping("/admin/coupon/issue")
    public Result<Map<String, Object>> adminIssue(@RequestBody Map<String, Object> body) {
        String presetKey = str(body, "presetKey");
        String customName = str(body, "customName");
        Integer totalCount = intv(body, "totalCount");
        Integer validDays = intv(body, "validDays");
        Integer limitPerUser = intv(body, "limitPerUser");
        return Result.success(marketingService.adminIssueCoupon(
                presetKey, customName, totalCount, validDays, limitPerUser));
    }

    /**
     * 全部券（平台券 + 商家券）
     */
    @GetMapping("/admin/coupon/list")
    public Result<List<Map<String, Object>>> adminCouponList() {
        return Result.success(marketingService.adminCouponList());
    }

    /**
     * 启停任意券
     */
    @PostMapping("/admin/coupon/status")
    public Result<Map<String, Object>> adminCouponStatus(@RequestBody Map<String, Object> body) {
        Long templateId = Long.valueOf(body.get("templateId").toString());
        Integer status = Integer.valueOf(body.get("status").toString());
        return Result.success(marketingService.adminSetCouponStatus(templateId, status));
    }
    private String str(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : m.get(k).toString();
    }

    private Integer intv(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : Integer.valueOf(m.get(k).toString());
    }
}