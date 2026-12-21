package com.tide.product.controller;

import com.tide.common.exception.BizException;
import com.tide.common.result.Result;
import com.tide.product.service.EnterpriseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 企业（品牌方）接口。
 *
 * <p>权限分层：
 * <ul>
 *   <li>{@code /api/enterprise/list} 等读接口：公开</li>
 *   <li>{@code /api/enterprise/idle/*}：企业审核个人闲置（仅 role=3）</li>
 *   <li>{@code /api/enterprise/product/*}：企业官方商品管理（仅 role=3）</li>
 *   <li>{@code /api/enterprise/my-idle} 等：个人卖家查看/撤回（登录即可）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/enterprise")
@RequiredArgsConstructor
public class EnterpriseController {

    private final EnterpriseService enterpriseService;

    // ---------- 公开：企业列表 ----------

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list() {
        return Result.success(enterpriseService.list());
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.success(enterpriseService.detail(id));
    }

    // ---------- 个人卖家：提交闲置 ----------

    /**
     * 提交闲置物品，交给企业审核
     */
    @PostMapping("/idle/submit")
    public Result<Map<String, Object>> submitIdle(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        Long enterpriseId = num(body, "enterpriseId");
        String title = str(body, "title");
        String category = str(body, "category");
        String brandName = str(body, "brandName");
        String styleTag = str(body, "styleTag");
        String conditionLevel = str(body, "conditionLevel");
        BigDecimal price = body.get("price") == null ? null : new BigDecimal(body.get("price").toString());
        Integer quantity = body.get("quantity") == null ? null : Integer.valueOf(body.get("quantity").toString());
        String images = str(body, "images");
        String description = str(body, "description");

        return Result.success(enterpriseService.submitIdle(userId, enterpriseId, title, category,
                brandName, styleTag, conditionLevel, price, quantity, images, description));
    }

    /**
     * 我提交的闲置（含审核状态）
     */
    @GetMapping("/my-idle")
    public Result<List<Map<String, Object>>> myIdle(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        return Result.success(enterpriseService.myIdleList(requireUid(headerUserId)));
    }

    /**
     * 撤回待审核的提交
     */
    @PostMapping("/idle/withdraw")
    public Result<Map<String, Object>> withdraw(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        Long auditId = num(body, "auditId");
        return Result.success(enterpriseService.withdrawIdle(userId, auditId));
    }

    // ---------- 企业：审核闲置 ----------

    /**
     * 待审核 / 全部闲置列表
     */
    @GetMapping("/idle/list")
    public Result<List<Map<String, Object>>> idleList(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(required = false) Integer status) {
        return Result.success(enterpriseService.enterpriseIdleList(requireUid(headerUserId), status));
    }

    /**
     * 审核：通过则自动上架，驳回需填原因
     */
    @PostMapping("/idle/audit")
    public Result<Map<String, Object>> auditIdle(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        Long auditId = num(body, "auditId");
        boolean pass = Boolean.TRUE.equals(body.get("pass"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("pass")));
        String remark = str(body, "remark");
        return Result.success(enterpriseService.auditIdle(userId, auditId, pass, remark));
    }

    @PutMapping("/idle/fulfilment")
    public Result<Map<String, Object>> idleFulfilment(
            @RequestHeader("X-User-Id") String userId, @RequestBody Map<String,Object> body) {
        return Result.success(enterpriseService.idleFulfilment(
                requireUid(userId), num(body, "auditId"), str(body, "returnTracking")));
    }

    // ---------- 企业：官方商品管理 ----------

    @GetMapping("/product/my")
    public Result<List<Map<String, Object>>> myProducts(@RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        return Result.success(enterpriseService.myProducts(requireUid(headerUserId)));
    }

    @PostMapping("/product/create")
    public Result<Map<String, Object>> createProduct(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        String name = str(body, "name");
        String subtitle = str(body, "subtitle");
        String category = str(body, "category");
        String styleTag = str(body, "styleTag");
        BigDecimal price = body.get("price") == null ? null : new BigDecimal(body.get("price").toString());
        BigDecimal originalPrice = body.get("originalPrice") == null
                ? null : new BigDecimal(body.get("originalPrice").toString());
        Integer stock = body.get("stock") == null ? null : Integer.valueOf(body.get("stock").toString());
        String image = str(body, "image");
        String description = str(body, "description");
        return Result.success(enterpriseService.createProduct(userId, name, subtitle, category,
                styleTag, price, originalPrice, stock, image, description));
    }

    @PostMapping("/product/delete")
    public Result<Map<String, Object>> deleteProduct(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        Long productId = num(body, "productId");
        return Result.success(enterpriseService.deleteProduct(userId, productId));
    }

    @PostMapping("/product/status")
    public Result<Map<String, Object>> setProductStatus(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestBody Map<String, Object> body) {
        Long userId = requireUid(headerUserId);
        Long productId = num(body, "productId");
        Integer status = Integer.valueOf(body.get("status").toString());
        return Result.success(enterpriseService.setProductStatus(userId, productId, status));
    }

    // ---------- 企业：概览 ----------

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        return Result.success(enterpriseService.stats(requireUid(headerUserId)));
    }


    /**
     * 从网关注入的请求头取真实用户 id。
     *
     * <p>绝不能从 body/query 读 userId —— 客户端可以随意伪造，
     * 那样任何用户都能冒充企业账号操作数据。
     */
    private Long requireUid(String headerUserId) {
        if (headerUserId == null || headerUserId.isBlank()) {
            throw new BizException(401, "请先登录");
        }
        try {
            return Long.valueOf(headerUserId.trim());
        } catch (NumberFormatException e) {
            throw new BizException(401, "登录状态异常，请重新登录");
        }
    }

    // ---------- 工具 ----------

    private String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : v.toString();
    }

    private Long num(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : Long.valueOf(v.toString());
    }
}
