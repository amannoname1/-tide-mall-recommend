package com.tide.order.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Order;
import com.tide.common.entity.OrderItem;
import com.tide.common.entity.Product;
import com.tide.common.result.Result;
import com.tide.order.mapper.OrderItemMapper;
import com.tide.order.mapper.OrderMapper;
import com.tide.order.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;

    /**
     * 近7天销售趋势
     */
    @GetMapping("/sales-trend")
    public Result<Map<String, Object>> salesTrend() {
        List<Order> orders = orderMapper.selectList(
            new LambdaQueryWrapper<Order>().ge(Order::getStatus, 1)
        );
        // 按天统计
        Map<String, Double> dailyAmount = new LinkedHashMap<>();
        Map<String, Integer> dailyCount = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            String day = today.minusDays(i).format(DateTimeFormatter.ofPattern("MM-dd"));
            dailyAmount.put(day, 0.0);
            dailyCount.put(day, 0);
        }
        for (Order o : orders) {
            if (o.getCreatedAt() == null) continue;
            String day = o.getCreatedAt().toLocalDate().format(DateTimeFormatter.ofPattern("MM-dd"));
            if (dailyAmount.containsKey(day)) {
                dailyAmount.merge(day, o.getTotalAmount().doubleValue(), Double::sum);
                dailyCount.merge(day, 1, Integer::sum);
            }
        }
        Map<String, Object> res = new HashMap<>();
        res.put("dates", new ArrayList<>(dailyAmount.keySet()));
        res.put("amounts", new ArrayList<>(dailyAmount.values()));
        res.put("counts", new ArrayList<>(dailyCount.values()));
        return Result.success(res);
    }

    /**
     * 风格销量分布
     */
    @GetMapping("/style-distribution")
    public Result<List<Map<String, Object>>> styleDistribution() {
        List<OrderItem> items = orderItemMapper.selectList(null);
        Map<Long, Integer> productQty = items.stream()
            .collect(Collectors.groupingBy(OrderItem::getProductId,
                Collectors.summingInt(OrderItem::getQuantity)));
        // 查商品风格
        Map<String, Integer> styleQty = new HashMap<>();
        for (Map.Entry<Long, Integer> e : productQty.entrySet()) {
            Product p = productMapper.selectById(e.getKey());
            if (p != null && p.getStyleTag() != null) {
                styleQty.merge(p.getStyleTag(), e.getValue(), Integer::sum);
            }
        }
        List<Map<String, Object>> list = styleQty.entrySet().stream()
            .map(e -> {
                Map<String, Object> m = new HashMap<>();
                m.put("name", e.getKey());
                m.put("value", e.getValue());
                return m;
            })
            .sorted((a, b) -> Integer.compare((Integer) b.get("value"), (Integer) a.get("value")))
            .collect(Collectors.toList());
        return Result.success(list);
    }

    /**
     * 热门商品TOP10
     */
    @GetMapping("/top-products")
    public Result<List<Map<String, Object>>> topProducts() {
        List<OrderItem> items = orderItemMapper.selectList(null);
        Map<Long, Integer> productQty = items.stream()
            .collect(Collectors.groupingBy(OrderItem::getProductId,
                Collectors.summingInt(OrderItem::getQuantity)));
        List<Map<String, Object>> list = productQty.entrySet().stream()
            .map(e -> {
                Product p = productMapper.selectById(e.getKey());
                Map<String, Object> m = new HashMap<>();
                m.put("id", e.getKey());
                m.put("name", p != null ? p.getName() : "未知商品");
                m.put("sales", e.getValue());
                m.put("styleTag", p != null ? p.getStyleTag() : "");
                return m;
            })
            .sorted((a, b) -> Integer.compare((Integer) b.get("sales"), (Integer) a.get("sales")))
            .limit(10)
            .collect(Collectors.toList());
        return Result.success(list);
    }

    /**
     * 概览统计
     */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        Long totalOrders = orderMapper.selectCount(null);
        Long paidOrders = orderMapper.selectCount(new LambdaQueryWrapper<Order>().ge(Order::getStatus, 1));
        List<Order> paid = orderMapper.selectList(new LambdaQueryWrapper<Order>().ge(Order::getStatus, 1));
        double totalAmount = paid.stream().mapToDouble(o -> o.getTotalAmount().doubleValue()).sum();
        Long totalProducts = productMapper.selectCount(null);

        Map<String, Object> res = new HashMap<>();
        res.put("totalOrders", totalOrders);
        res.put("paidOrders", paidOrders);
        res.put("totalAmount", Math.round(totalAmount * 100) / 100.0);
        res.put("totalProducts", totalProducts);
        return Result.success(res);
    }

    /**
     * 经营看板（后台首页用）。
     *
     * <p>一次性返回看板需要的所有指标，避免前端发十几个请求：
     * <ul>
     *   <li>核心指标：成交额、订单数、客单价、优惠总额</li>
     *   <li>转化漏斗：下单 → 支付 → 发货 → 完成</li>
     *   <li>近 7 天趋势</li>
     *   <li>风格分布、热销榜</li>
     * </ul>
     */
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        Map<String, Object> res = new LinkedHashMap<>();

        List<Order> all = orderMapper.selectList(null);
        List<Order> paid = all.stream()
                .filter(o -> o.getStatus() != null && o.getStatus() >= 1 && o.getStatus() != 4)
                .collect(Collectors.toList());

        // ---- 核心指标 ----
        double gmv = paid.stream()
                .mapToDouble(o -> o.getTotalAmount() == null ? 0 : o.getTotalAmount().doubleValue())
                .sum();
        double discount = all.stream()
                .mapToDouble(o -> o.getDiscountAmount() == null ? 0 : o.getDiscountAmount().doubleValue())
                .sum();
        long paidCount = paid.size();
        double avgOrder = paidCount > 0 ? gmv / paidCount : 0;

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("gmv", Math.round(gmv * 100) / 100.0);
        kpi.put("orderCount", all.size());
        kpi.put("paidCount", paidCount);
        kpi.put("avgOrder", Math.round(avgOrder * 100) / 100.0);
        kpi.put("discountTotal", Math.round(discount * 100) / 100.0);
        res.put("kpi", kpi);

        // ---- 转化漏斗 ----
        long created = all.size();
        long paidStage = all.stream().filter(o -> o.getStatus() != null && o.getStatus() >= 1).count();
        long shippedStage = all.stream().filter(o -> o.getStatus() != null && o.getStatus() >= 2 && o.getStatus() != 4).count();
        long doneStage = all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 3).count();

        List<Map<String, Object>> funnel = new ArrayList<>();
        funnel.add(funnelNode("提交订单", created, created));
        funnel.add(funnelNode("完成支付", paidStage, created));
        funnel.add(funnelNode("商家发货", shippedStage, created));
        funnel.add(funnelNode("交易完成", doneStage, created));
        res.put("funnel", funnel);

        // ---- 近 7 天趋势 ----
        Map<String, Double> dailyAmount = new LinkedHashMap<>();
        Map<String, Integer> dailyCount = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            String day = today.minusDays(i).format(DateTimeFormatter.ofPattern("MM-dd"));
            dailyAmount.put(day, 0.0);
            dailyCount.put(day, 0);
        }
        for (Order o : paid) {
            if (o.getCreatedAt() == null) continue;
            String day = o.getCreatedAt().toLocalDate().format(DateTimeFormatter.ofPattern("MM-dd"));
            if (dailyAmount.containsKey(day)) {
                dailyAmount.merge(day, o.getTotalAmount() == null ? 0 : o.getTotalAmount().doubleValue(), Double::sum);
                dailyCount.merge(day, 1, Integer::sum);
            }
        }
        Map<String, Object> trend = new LinkedHashMap<>();
        trend.put("dates", new ArrayList<>(dailyAmount.keySet()));
        trend.put("amounts", new ArrayList<>(dailyAmount.values()));
        trend.put("counts", new ArrayList<>(dailyCount.values()));
        res.put("trend", trend);

        // ---- 风格分布 + 热销榜 ----
        List<OrderItem> items = orderItemMapper.selectList(null);
        Map<Long, Integer> productQty = items.stream()
                .collect(Collectors.groupingBy(OrderItem::getProductId,
                        Collectors.summingInt(OrderItem::getQuantity)));

        Map<String, Integer> styleQty = new HashMap<>();
        Map<String, Double> styleGmv = new HashMap<>();
        List<Map<String, Object>> topList = new ArrayList<>();

        for (Map.Entry<Long, Integer> e : productQty.entrySet()) {
            Product p = productMapper.selectById(e.getKey());
            if (p == null) continue;
            if (p.getStyleTag() != null) {
                styleQty.merge(p.getStyleTag(), e.getValue(), Integer::sum);
                double amt = p.getPrice() == null ? 0 : p.getPrice().doubleValue() * e.getValue();
                styleGmv.merge(p.getStyleTag(), amt, Double::sum);
            }
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("image", p.getImage());
            m.put("sales", e.getValue());
            m.put("styleTag", p.getStyleTag());
            m.put("ratingAvg", p.getRatingAvg());
            topList.add(m);
        }
        topList.sort((a, b) -> Integer.compare((Integer) b.get("sales"), (Integer) a.get("sales")));

        List<Map<String, Object>> styleDist = new ArrayList<>();
        for (Map.Entry<String, Integer> e : styleQty.entrySet()) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", e.getKey());
            m.put("value", e.getValue());
            m.put("gmv", Math.round(styleGmv.getOrDefault(e.getKey(), 0.0) * 100) / 100.0);
            styleDist.add(m);
        }
        styleDist.sort((a, b) -> Integer.compare((Integer) b.get("value"), (Integer) a.get("value")));

        res.put("styleDistribution", styleDist);
        res.put("topProducts", topList.stream().limit(10).collect(Collectors.toList()));

        return Result.success(res);
    }

    private Map<String, Object> funnelNode(String name, long value, long base) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("value", value);
        // 相对第一步的转化率
        m.put("rate", base > 0 ? Math.round(value * 1000.0 / base) / 10.0 : 0.0);
        return m;
    }
}
