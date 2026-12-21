package com.tide.order.controller;

import com.tide.common.result.Result;
import com.tide.order.service.OrderReturnService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/order/returns")
@RequiredArgsConstructor
public class OrderReturnController {
    private final OrderReturnService returns;

    public record Request(long itemId, String reason) {}
    public record Action(String type, String detail) {}

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestHeader("X-User-Id") long userId,
                                                  @RequestHeader("X-User-Role") int role,
                                                  @RequestParam(defaultValue = "false") boolean seller) {
        return Result.success(returns.list(userId, role, seller));
    }

    @PostMapping
    public Result<Void> request(@RequestHeader("X-User-Id") long userId, @RequestBody Request request) {
        returns.request(userId, request.itemId(), request.reason());
        return Result.success(null);
    }

    @PutMapping("/{id}")
    public Result<Void> act(@RequestHeader("X-User-Id") long userId, @RequestHeader("X-User-Role") int role,
                            @PathVariable long id, @RequestBody Action action) {
        returns.act(userId, role, id, action.type(), action.detail());
        return Result.success(null);
    }
}
