package com.tide.order.controller;

import com.tide.common.result.Result;
import com.tide.order.service.StoreAlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/order/alerts")
@RequiredArgsConstructor
public class StoreAlertController {
    private final StoreAlertService alerts;

    public record Subscription(String kind, Long subjectId, String sizeLabel, BigDecimal targetPrice) {}

    @PutMapping
    public Result<Void> subscribe(@RequestHeader("X-User-Id") long userId, @RequestBody Subscription request) {
        alerts.subscribe(userId, request.kind(), request.subjectId(), request.sizeLabel(), request.targetPrice());
        return Result.success(null);
    }

    @GetMapping("/shop/{id}")
    public Result<Boolean> follows(@RequestHeader("X-User-Id") long userId, @PathVariable long id) {
        return Result.success(alerts.follows(userId, id));
    }

    @PutMapping("/shop/{id}")
    public Result<Boolean> follow(@RequestHeader("X-User-Id") long userId, @PathVariable long id,
                                  @RequestParam boolean following) {
        alerts.follow(userId, id, following);
        return Result.success(following);
    }
}
