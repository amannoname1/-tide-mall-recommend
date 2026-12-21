package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Order;
import com.tide.common.entity.OrderLogistics;
import com.tide.order.mapper.OrderLogisticsMapper;
import com.tide.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单物流轨迹服务。
 *
 * <h3>设计思路</h3>
 * 物流不是一个状态字段，而是一条<b>时间轴</b>。
 * 每次订单状态推进都追加一条节点记录，前端按时间正序渲染成时间轴，
 * 用户能看到"什么时候下的单、什么时候发的货、现在到哪了"。
 *
 * <p>节点是<b>只追加</b>的，不修改历史记录——这符合真实物流语义，
 * 也让时间轴天然具备可追溯性。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogisticsService {

    private final OrderLogisticsMapper logisticsMapper;
    private final OrderMapper orderMapper;

    /**
     * 追加一个物流节点
     */
    @Transactional
    public void append(Long orderId, String node, String title, String description, String operator) {
        Order order = orderMapper.selectById(orderId);

        OrderLogistics ol = new OrderLogistics();
        ol.setOrderId(orderId);
        ol.setOrderNo(order != null ? order.getOrderNo() : null);
        ol.setNode(node);
        ol.setTitle(title);
        ol.setDescription(description);
        ol.setOperator(operator);
        ol.setCreatedAt(LocalDateTime.now());
        logisticsMapper.insert(ol);

        log.info("订单 {} 物流节点: {} - {}", orderId, node, title);
    }

    /**
     * 查询某订单的完整轨迹（按时间正序）
     */
    public List<OrderLogistics> timeline(Long orderId) {
        return logisticsMapper.selectList(new LambdaQueryWrapper<OrderLogistics>()
                .eq(OrderLogistics::getOrderId, orderId)
                .orderByAsc(OrderLogistics::getCreatedAt));
    }

    /**
     * 时间轴视图：把已有节点与"完整流程"对照，
     * 前端可直接渲染出"已完成 / 进行中 / 未开始"三种状态。
     */
    public Map<String, Object> timelineView(Long orderId) {
        Map<String, Object> out = new LinkedHashMap<>();

        // 历史订单可能没有完整的轨迹记录（功能上线前的旧数据）。
        // 先按订单当前状态补齐基础节点，避免时间轴出现"已发货但没付款"这种矛盾。
        backfillFromStatus(orderId);

        // 标准流程节点（按顺序）
        // 先付款后接单：付款后由商家接单、备货、发货，
        // 运输完成后商家标记"运输完成"，最后由买家签收。
        String[][] steps = {
                {OrderLogistics.NODE_CREATED,     "提交订单",   "订单已创建，等待付款"},
                {OrderLogistics.NODE_PAID,        "支付成功",   "款项已到账，等待商家接单"},
                {OrderLogistics.NODE_WAIT_ACCEPT, "商家待接单", "商家正在确认订单"},
                {OrderLogistics.NODE_ACCEPTED,    "商家已接单", "商家已确认订单"},
                {OrderLogistics.NODE_WAIT_SHIP,   "商家待发货", "商家正在备货"},
                {OrderLogistics.NODE_SHIPPED,     "商家已发货", "商品已交付物流"},
                {OrderLogistics.NODE_TRANSPORT,   "运输中",     "包裹正在运往目的地"},
                {OrderLogistics.NODE_ARRIVED,     "运输完成",   "包裹已到达，等待签收"},
                {OrderLogistics.NODE_SIGNED,      "已签收",     "买家已签收，感谢购买"},
                {OrderLogistics.NODE_COMPLETED,   "交易完成",   "订单已完成，欢迎评价"}
        };

        List<OrderLogistics> actual = timeline(orderId);
        // 节点 -> 实际记录
        Map<String, OrderLogistics> map = new LinkedHashMap<>();
        for (OrderLogistics ol : actual) {
            map.put(ol.getNode(), ol); // 同节点保留最后一条
        }

        List<Map<String, Object>> nodes = new ArrayList<>();
        boolean allDone = true;
        boolean foundCurrent = false;

        for (String[] s : steps) {
            Map<String, Object> n = new LinkedHashMap<>();
            OrderLogistics rec = map.get(s[0]);
            boolean done = rec != null;
            if (!done) {
                allDone = false;
            }
            n.put("node", s[0]);
            n.put("title", s[1]);
            n.put("description", s[2]);
            n.put("done", done);
            n.put("time", rec != null ? rec.getCreatedAt() : null);
            n.put("detail", rec != null ? rec.getDescription() : null);
            n.put("operator", rec != null ? rec.getOperator() : null);
            n.put("current", false);
            nodes.add(n);
        }

        // 标记"当前进度"：取第一个未完成的节点。
        // 关键细节：如果所有节点都完成了，就不应该再有任何"进行中"标记，
        // 否则会出现"交易完成但显示派送中"的矛盾（历史订单常见）。
        String currentNode = null;
        if (!allDone) {
            for (Map<String, Object> n : nodes) {
                if (!Boolean.TRUE.equals(n.get("done"))) {
                    n.put("current", true);
                    currentNode = String.valueOf(n.get("title"));
                    break;
                }
            }
        }

        out.put("nodes", nodes);
        out.put("current", currentNode);
        out.put("finished", allDone);
        return out;
    }

    /**
     * 按订单状态补齐缺失的前置节点。
     *
     * <p>背景：物流功能上线前的历史订单没有轨迹记录，
     * 直接展示会出现"已发货但支付节点未完成"的矛盾。
     * 这里根据 order.status 反推应该存在哪些节点，
     * 缺哪个补哪个（用订单创建时间做基准，保证顺序正确）。
     *
     * <p>只补"必然发生过"的节点：
     * status≥1 说明付过款；status≥2 说明发过货；status=3 说明已完成。
     */
    @Transactional
    public void backfillFromStatus(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || order.getStatus() == null) {
            return;
        }

        List<OrderLogistics> existing = logisticsMapper.selectList(
                new LambdaQueryWrapper<OrderLogistics>().eq(OrderLogistics::getOrderId, orderId));
        List<String> have = new ArrayList<>();
        for (OrderLogistics ol : existing) {
            have.add(ol.getNode());
        }

        LocalDateTime base = order.getCreatedAt() != null
                ? order.getCreatedAt() : LocalDateTime.now();

        // 补位节点的时间不能晚于"现在"，否则时间轴会出现"还没到的时间已经发生"
        LocalDateTime now = LocalDateTime.now();

        int status = order.getStatus();
        // 审核状态：0 待接单 1 已接单 2 已拒单
        Integer audit = order.getAuditStatus();

        if (!have.contains(OrderLogistics.NODE_CREATED)) {
            insertAt(order, OrderLogistics.NODE_CREATED, "提交订单",
                    "订单已创建，等待付款", "用户", cap(base, now));
        }

        if (status >= 1 && !have.contains(OrderLogistics.NODE_PAID)) {
            insertAt(order, OrderLogistics.NODE_PAID, "支付成功",
                    "款项已到账，等待商家接单", "系统", cap(base.plusMinutes(3), now));
        }
        // 付款后就一定经历过"商家待接单"（不管后面接没接单）
        if (status >= 1 && !have.contains(OrderLogistics.NODE_WAIT_ACCEPT)) {
            insertAt(order, OrderLogistics.NODE_WAIT_ACCEPT, "商家待接单",
                    "商家已收到订单通知", "系统", cap(base.plusMinutes(5), now));
        }

        // 已接单
        if (status >= 1 && audit != null && audit == 1
                && !have.contains(OrderLogistics.NODE_ACCEPTED)) {
            insertAt(order, OrderLogistics.NODE_ACCEPTED, "商家已接单",
                    "商家已确认订单，正在备货", "商家", cap(base.plusMinutes(30), now));
        }

        // 已接单但还没发货：出现"商家待发货"
        if (status == 1 && audit != null && audit == 1
                && !have.contains(OrderLogistics.NODE_WAIT_SHIP)) {
            insertAt(order, OrderLogistics.NODE_WAIT_SHIP, "商家待发货",
                    "商家正在备货", "商家", cap(base.plusHours(2), now));
        }

        if (status >= 2 && !have.contains(OrderLogistics.NODE_SHIPPED)) {
            insertAt(order, OrderLogistics.NODE_SHIPPED, "商家已发货",
                    "商品已交付物流", "商家", cap(base.plusHours(8), now));
        }

        if (status >= 2 && !have.contains(OrderLogistics.NODE_TRANSPORT)) {
            insertAt(order, OrderLogistics.NODE_TRANSPORT, "运输中",
                    "包裹正在运往目的地", "物流", cap(base.plusHours(12), now));
        }

        // 已签收或已完成，说明必然经历过"运输完成"
        if (status >= 3 && !have.contains(OrderLogistics.NODE_ARRIVED)) {
            insertAt(order, OrderLogistics.NODE_ARRIVED, "运输完成",
                    "包裹已到达，等待签收", "物流", cap(base.plusHours(30), now));
        }

        if (status >= 3 && !have.contains(OrderLogistics.NODE_SIGNED)) {
            insertAt(order, OrderLogistics.NODE_SIGNED, "已签收",
                    "买家已签收，感谢购买", "买家", cap(base.plusHours(36), now));
        }
    }

    /**
     * 把预估时间限制在"现在"之前。
     * 真实业务里签收时间就是事实发生时间，不可能在未来。
     */
    private LocalDateTime cap(LocalDateTime estimated, LocalDateTime now) {
        return estimated.isAfter(now) ? now : estimated;
    }

    private void insertAt(Order order, String node, String title, String desc,
                          String operator, LocalDateTime time) {
        OrderLogistics ol = new OrderLogistics();
        ol.setOrderId(order.getId());
        ol.setOrderNo(order.getOrderNo());
        ol.setNode(node);
        ol.setTitle(title);
        ol.setDescription(desc);
        ol.setOperator(operator);
        ol.setCreatedAt(time);
        logisticsMapper.insert(ol);
    }

    /**
     * 按订单状态自动补记节点。
     *
     * <p>用于历史订单没有轨迹记录时兜底：
     * 至少让用户看到"已下单/已支付"这类基础信息，而不是空白。
     */
    @Transactional
    public void ensureBaseline(Order order) {
        if (order == null) {
            return;
        }
        Long exists = logisticsMapper.selectCount(new LambdaQueryWrapper<OrderLogistics>()
                .eq(OrderLogistics::getOrderId, order.getId()));
        if (exists != null && exists > 0) {
            return;
        }

        append(order.getId(), OrderLogistics.NODE_CREATED, "提交订单",
                "订单已创建，等待付款", "系统");
        if (order.getStatus() != null && order.getStatus() >= 1) {
            append(order.getId(), OrderLogistics.NODE_PAID, "支付成功",
                    "款项已到账，等待商家发货", "系统");
        }
    }
}
