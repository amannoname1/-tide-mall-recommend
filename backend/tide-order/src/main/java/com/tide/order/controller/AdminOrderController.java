package com.tide.order.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tide.common.entity.Order;
import com.tide.common.entity.OrderItem;
import com.tide.common.entity.OrderLogistics;
import com.tide.common.result.Result;
import com.tide.order.mapper.OrderItemMapper;
import com.tide.order.mapper.OrderMapper;
import com.tide.order.service.LogisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final LogisticsService logisticsService;

    @GetMapping("/list")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Order> qw = new LambdaQueryWrapper<>();
        if (status != null) {
            qw.eq(Order::getStatus, status);
        }
        qw.orderByDesc(Order::getCreatedAt);
        Page<Order> p = orderMapper.selectPage(new Page<>(page, size), qw);

        // 查订单项
        List<Long> orderIds = p.getRecords().stream().map(Order::getId).collect(Collectors.toList());
        Map<Long, List<OrderItem>> itemMap = new HashMap<>();
        if (!orderIds.isEmpty()) {
            List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().in(OrderItem::getOrderId, orderIds)
            );
            itemMap.putAll(items.stream().collect(Collectors.groupingBy(OrderItem::getOrderId)));
        }

        List<Map<String, Object>> list = p.getRecords().stream().map(o -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("userId", o.getUserId());
            m.put("totalAmount", o.getTotalAmount());
            m.put("status", o.getStatus());
            m.put("createdAt", o.getCreatedAt());
            m.put("items", itemMap.getOrDefault(o.getId(), List.of()));
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> res = new HashMap<>();
        res.put("list", list);
        res.put("total", p.getTotal());
        return Result.success(res);
    }

    @PutMapping("/ship/{id}")
    public Result<Void> ship(@PathVariable Long id) {
        Order order = new Order();
        order.setId(id);
        order.setStatus(2); // 已发货
        orderMapper.updateById(order);

        // 物流时间轴：发货 + 运输中
        // 真实系统里"运输中"由物流商回调驱动，这里在发货时一并写入，
        // 让用户能立刻看到完整的进度感。
        logisticsService.append(id, OrderLogistics.NODE_SHIPPED,
                "商家已发货", "商品已交付物流，运单号 SF" + System.currentTimeMillis() % 1000000000L,
                "仓库");
        logisticsService.append(id, OrderLogistics.NODE_TRANSPORT,
                "运输中", "包裹正在运往目的地分拨中心", "顺丰速运");
        return Result.success();
    }

    @PutMapping("/status/{id}")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        Order order = new Order();
        order.setId(id);
        order.setStatus(status);
        orderMapper.updateById(order);

        // 状态推进时同步补物流节点，保证时间轴与订单状态一致
        switch (status) {
            case 2 -> logisticsService.append(id, OrderLogistics.NODE_SHIPPED,
                    "商家已发货", "商品已交付物流", "仓库");
            case 3 -> {
                logisticsService.append(id, OrderLogistics.NODE_SIGNED,
                        "已签收", "包裹已送达，感谢购买", "快递员");
                logisticsService.append(id, OrderLogistics.NODE_COMPLETED,
                        "交易完成", "订单已完成，欢迎评价", "系统");
            }
            default -> { }
        }
        return Result.success();
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        Long total = orderMapper.selectCount(null);
        Long paid = orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getStatus, 1));
        Long shipped = orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getStatus, 2));
        Long completed = orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getStatus, 3));
        Map<String, Object> res = new HashMap<>();
        res.put("total", total);
        res.put("paid", paid);
        res.put("shipped", shipped);
        res.put("completed", completed);
        return Result.success(res);
    }
}
