package com.tide.product.controller;

import com.tide.common.entity.ProductCert;
import com.tide.common.result.Result;
import com.tide.product.service.ProductCertService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 商品鉴定与溯源接口。
 */
@RestController
@RequestMapping("/api/cert")
@RequiredArgsConstructor
public class CertController {

    private final ProductCertService certService;

    /**
     * 按鉴定码验真（公开接口，无需登录 —— 买家拿到实物即可查询）
     */
    @GetMapping("/verify")
    public Result<Map<String, Object>> verify(@RequestParam String certNo) {
        return Result.success(certService.verify(certNo));
    }

    /**
     * 商品详情页的鉴定摘要
     */
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam Long productId) {
        return Result.success(certService.summary(productId));
    }

    /**
     * 某商品的鉴定记录列表
     */
    @GetMapping("/list")
    public Result<List<ProductCert>> list(@RequestParam Long productId) {
        return Result.success(certService.listByProduct(productId));
    }

    /**
     * 批量签发证书（管理员，初始化演示数据用）
     */
    @PostMapping("/issue-all")
    public Result<Map<String, Object>> issueAll() {
        int created = certService.issueAll();
        return Result.success(Map.of("created", created));
    }

    /**
     * 为指定商品签发证书（管理员）
     */
    @PostMapping("/issue")
    public Result<ProductCert> issue(@RequestBody Map<String, Object> body) {
        Long productId = Long.valueOf(body.get("productId").toString());
        String inspector = body.get("inspector") == null ? null : body.get("inspector").toString();
        String material = body.get("material") == null ? null : body.get("material").toString();
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        return Result.success(certService.issue(productId, null, inspector, material, remark));
    }
}