package com.tide.product.controller;

import com.tide.common.result.Result;
import com.tide.product.service.UserListingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户自主上架接口（C2C 出售）。
 */
@RestController
@RequestMapping("/api/listing")
@RequiredArgsConstructor
public class UserListingController {

    private final UserListingService listingService;

    /**
     * 上架表单的可选项（分类/风格/成色）
     */
    @GetMapping("/options")
    public Result<Map<String, Object>> options() {
        return Result.success(listingService.options());
    }

    /**
     * 发布商品（出售）。
     *
     * <p>所有必填项由服务端二次校验，前端校验只是体验优化。
     */
    @PostMapping("/publish")
    public Result<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        Object uid = body.get("userId");
        if (uid == null) {
            return Result.error(400, "请先登录");
        }
        Long userId = Long.valueOf(uid.toString());
        return Result.success(listingService.publish(userId, body));
    }

    /**
     * 我上架的商品
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam Long userId) {
        return Result.success(listingService.myListings(userId));
    }

    /**
     * 下架 / 重新上架
     */
    @PostMapping("/status")
    public Result<Map<String, Object>> status(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long productId = Long.valueOf(body.get("productId").toString());
        Integer status = Integer.valueOf(body.get("status").toString());
        return Result.success(listingService.setStatus(userId, productId, status));
    }
}