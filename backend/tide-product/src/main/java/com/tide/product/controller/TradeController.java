package com.tide.product.controller;

import com.tide.common.result.Result;
import com.tide.product.service.TradeMatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 求购 / 挂单 / 撮合接口（仿得物双边市场）。
 */
@RestController
@RequestMapping("/api/trade")
@RequiredArgsConstructor
public class TradeController {

    private final TradeMatchService matchService;

    /**
     * 盘口：最低卖价 / 最高买价 / 买卖档位
     */
    @GetMapping("/market")
    public Result<Map<String, Object>> market(@RequestParam Long productId) {
        return Result.success(matchService.market(productId));
    }

    /**
     * 买家出价求购（价格合适立即成交，否则挂单）
     */
    @PostMapping("/ask")
    public Result<Map<String, Object>> ask(@RequestBody Map<String, Object> body) {
        Long productId = Long.valueOf(body.get("productId").toString());
        Long buyerId = Long.valueOf(body.get("buyerId").toString());
        BigDecimal price = new BigDecimal(body.get("price").toString());
        int quantity = body.get("quantity") == null ? 1 : Integer.parseInt(body.get("quantity").toString());
        return Result.success(matchService.placeAsk(productId, buyerId, price, quantity));
    }

    /**
     * 卖家挂单
     */
    @PostMapping("/listing")
    public Result<Map<String, Object>> listing(@RequestBody Map<String, Object> body) {
        Long productId = Long.valueOf(body.get("productId").toString());
        Long sellerId = Long.valueOf(body.get("sellerId").toString());
        BigDecimal price = new BigDecimal(body.get("price").toString());
        int quantity = body.get("quantity") == null ? 1 : Integer.parseInt(body.get("quantity").toString());
        return Result.success(matchService.placeListing(productId, sellerId, price, quantity));
    }

    /**
     * 我的求购单
     */
    @GetMapping("/my-asks")
    public Result<List<Map<String, Object>>> myAsks(@RequestParam Long userId) {
        return Result.success(matchService.myAsks(userId));
    }

    /**
     * 我的挂单
     */
    @GetMapping("/my-listings")
    public Result<List<Map<String, Object>>> myListings(@RequestParam Long userId) {
        return Result.success(matchService.myListings(userId));
    }

    /**
     * 取消求购
     */
    @PostMapping("/ask/cancel")
    public Result<Map<String, Object>> cancel(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long askId = Long.valueOf(body.get("askId").toString());
        return Result.success(matchService.cancelAsk(userId, askId));
    }

    /**
     * 价格走势
     */
    @GetMapping("/price-trend")
    public Result<List<Map<String, Object>>> priceTrend(@RequestParam Long productId,
                                                        @RequestParam(defaultValue = "30") Integer days) {
        return Result.success(matchService.priceTrend(productId, days));
    }
}