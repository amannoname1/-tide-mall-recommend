package com.tide.order.controller;

import com.tide.common.result.Result;
import com.tide.order.service.LogisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 订单物流轨迹接口。
 */
@RestController
@RequestMapping("/api/logistics")
@RequiredArgsConstructor
public class LogisticsController {

    private final LogisticsService logisticsService;

    /**
     * 订单物流时间轴
     */
    @GetMapping("/timeline")
    public Result<Map<String, Object>> timeline(@RequestParam Long orderId) {
        return Result.success(logisticsService.timelineView(orderId));
    }
}