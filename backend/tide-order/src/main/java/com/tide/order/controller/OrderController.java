package com.tide.order.controller;

import com.tide.common.entity.Order;
import com.tide.common.entity.OrderItem;
import com.tide.common.result.Result;
import com.tide.order.service.CartService;
import com.tide.order.service.OrderService;
import com.tide.order.vo.CartItemVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 订单与行为接口
 */
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final CartService cartService;
    private final OrderService orderService;

    public OrderController(CartService cartService, OrderService orderService) {
        this.cartService = cartService;
        this.orderService = orderService;
    }

    // ---------- 购物车 ----------
    @PostMapping("/cart/add")
    public Result<Void> addCart(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long productId = Long.valueOf(body.get("productId").toString());
        Integer quantity = body.get("quantity") == null ? 1 : Integer.valueOf(body.get("quantity").toString());
        cartService.add(userId, productId, quantity, (String) body.get("sizeLabel"));
        orderService.recordBehavior(userId, productId, "cart");
        return Result.success();
    }

    @GetMapping("/cart/list")
    public Result<List<CartItemVO>> cartList(@RequestParam Long userId) {
        return Result.success(cartService.listByUser(userId));
    }

    @DeleteMapping("/cart/{id}")
    public Result<Void> removeCart(@RequestParam Long userId, @PathVariable Long id) {
        cartService.remove(userId, id);
        return Result.success();
    }

    /**
     * 修改购物车商品数量（覆盖语义，受库存约束）
     */
    @PostMapping("/cart/quantity")
    public Result<Map<String, Object>> updateCartQuantity(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long cartId = Long.valueOf(body.get("cartId").toString());
        Integer quantity = Integer.valueOf(body.get("quantity").toString());
        int qty = cartService.updateQuantity(userId, cartId, quantity);
        return Result.success(Map.of("success", true, "quantity", qty));
    }

    // ---------- 订单 ----------
    @PostMapping("/create")
    public Result<Long> create(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long userCouponId = body.get("userCouponId") == null
                ? null : Long.valueOf(body.get("userCouponId").toString());
        // 收货地址必填：没有地址商家无法发货
        Long addressId = body.get("addressId") == null
                ? null : Long.valueOf(body.get("addressId").toString());
        String remark = body.get("buyerRemark") == null ? null : body.get("buyerRemark").toString();
        return Result.success(orderService.createFromCart(userId, userCouponId, addressId, remark));
    }

    @GetMapping("/list")
    public Result<List<Order>> orders(@RequestParam Long userId) {
        return Result.success(orderService.listByUser(userId));
    }

    /**
     * 取消订单（回滚库存、退回余额与优惠券）
     */
    @PostMapping("/cancel")
    public Result<Map<String, Object>> cancel(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        return Result.success(orderService.cancel(userId, orderId));
    }

    /**
     * 我卖出的订单（卖家视角）
     */
    @GetMapping("/sold")
    public Result<List<Map<String, Object>>> sold(@RequestParam Long sellerId) {
        return Result.success(orderService.listSoldBy(sellerId));
    }

    /**
     * 买家确认收货（C2C 闭环最后一环，同时结算货款给卖家）
     */
    @PostMapping("/confirm")
    public Result<Map<String, Object>> confirm(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        return Result.success(orderService.confirmReceive(userId, orderId));
    }

    /**
     * 卖家发货
     */
    @PostMapping("/ship")
    public Result<Map<String, Object>> ship(@RequestBody Map<String, Object> body) {
        Long sellerId = Long.valueOf(body.get("sellerId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        return Result.success(orderService.shipBySeller(sellerId, orderId));
    }

    /**
     * 商家审核订单：接单（pass=true）或拒单（pass=false）
     */
    @PostMapping("/audit")
    public Result<Map<String, Object>> audit(@RequestBody Map<String, Object> body) {
        Long sellerId = Long.valueOf(body.get("sellerId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        boolean pass = Boolean.parseBoolean(String.valueOf(body.get("pass")));
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        return Result.success(orderService.auditOrder(sellerId, orderId, pass, remark));
    }

    /**
     * 待审核订单数（商家中心角标）
     */
    @GetMapping("/pending-audit")
    public Result<Long> pendingAudit(@RequestParam Long sellerId) {
        return Result.success(orderService.countPendingAudit(sellerId));
    }

    /**
     * 订单明细（评价时需要知道订单里有哪些商品）
     */
    @GetMapping("/items/{orderId}")
    public Result<List<OrderItem>> items(@PathVariable Long orderId,
                                         @RequestHeader("X-User-Id") Long userId) {
        return Result.success(orderService.listItemsForBuyer(orderId, userId));
    }

    // ---------- 沙箱支付 ----------
    @PostMapping("/pay")
    public Result<Map<String, Object>> pay(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        String payType = body.get("payType") == null ? "balance" : body.get("payType").toString();
        return Result.success(orderService.pay(userId, orderId, payType));
    }

    // ---------- 行为 ----------
    @PostMapping("/behavior")
    public Result<Void> behavior(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long productId = Long.valueOf(body.get("productId").toString());
        String type = body.get("behaviorType").toString();
        orderService.recordBehavior(userId, productId, type);
        return Result.success();
    }

    @GetMapping("/behavior/stats")
    public Result<Map<String, Object>> behaviorStats() {
        return Result.success(orderService.behaviorStats());
    }
    /**
     * 商家标记"运输完成"，之后买家才能签收
     */
    @PostMapping("/arrived")
    public Result<Map<String, Object>> markArrived(@RequestBody Map<String, Object> body) {
        Long sellerId = Long.valueOf(body.get("sellerId").toString());
        Long orderId = Long.valueOf(body.get("orderId").toString());
        return Result.success(orderService.markArrived(sellerId, orderId));
    }}
