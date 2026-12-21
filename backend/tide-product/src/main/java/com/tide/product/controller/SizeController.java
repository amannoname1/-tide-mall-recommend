package com.tide.product.controller;

import com.tide.common.entity.ProductSize;
import com.tide.common.result.Result;
import com.tide.product.service.SizeAssistantService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 尺码助手接口。
 */
@RestController
@RequestMapping("/api/size")
@RequiredArgsConstructor
public class SizeController {

    private final SizeAssistantService sizeService;

    /**
     * 商品尺码表（公开）
     */
    @GetMapping("/chart")
    public Result<List<ProductSize>> chart(@RequestParam Long productId) {
        return Result.success(sizeService.sizeChart(productId));
    }

    /**
     * 尺码推荐
     *
     * @param bodyType 偏瘦/标准/偏壮，可为空
     */
    @GetMapping("/recommend")
    public Result<Map<String, Object>> recommend(@RequestParam Long productId,
                                                 @RequestParam(required = false) Integer height,
                                                 @RequestParam(required = false) Integer weight,
                                                 @RequestParam(required = false) String bodyType) {
        return Result.success(sizeService.recommend(productId, height, weight, bodyType));
    }
}