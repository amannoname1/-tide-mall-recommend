package com.tide.product.controller;

import com.tide.common.entity.Shop;
import com.tide.common.result.Result;
import com.tide.product.service.ShopApplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 开店申请接口。
 *
 * <p>权限说明：
 * <ul>
 *   <li>/apply、/my：任何登录用户（普通用户申请开店）；</li>
 *   <li>/audit/**：仅管理员，网关 ADMIN_LIST 拦截。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/shop-apply")
@RequiredArgsConstructor
public class ShopApplyController {

    private final ShopApplyService applyService;

    /**
     * 提交开店申请
     */
    @PostMapping("/apply")
    public Result<Map<String, Object>> apply(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        String shopName = str(body, "shopName");
        String shopDesc = str(body, "shopDesc");
        String contactPhone = str(body, "contactPhone");
        String location = str(body, "location");
        return Result.success(applyService.apply(userId, shopName, shopDesc, contactPhone, location));
    }

    /**
     * 我的申请记录
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam Long userId) {
        return Result.success(applyService.myApplies(userId));
    }

    /**
     * 管理员：申请列表（status 为空查全部）
     */
    @GetMapping("/admin/list")
    public Result<List<Map<String, Object>>> adminList(
            @RequestParam(required = false) Integer status) {
        return Result.success(applyService.listAll(status));
    }

    /**
     * 管理员：审核通过 / 拒绝
     */
    @PostMapping("/admin/audit")
    public Result<Map<String, Object>> audit(@RequestBody Map<String, Object> body) {
        Long applyId = Long.valueOf(body.get("applyId").toString());
        boolean pass = Boolean.parseBoolean(String.valueOf(body.get("pass")));
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        return Result.success(applyService.audit(applyId, pass, reason));
    }

    /**
     * 商家：我的店铺
     */
    @GetMapping("/my-shop")
    public Result<Shop> myShop(@RequestParam Long userId) {
        return Result.success(applyService.myShop(userId));
    }

    private String str(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : m.get(k).toString();
    }
}