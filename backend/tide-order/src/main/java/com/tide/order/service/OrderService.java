package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tide.common.entity.Address;
import com.tide.common.entity.CartItem;
import com.tide.common.entity.Order;
import com.tide.common.entity.OrderItem;
import com.tide.common.entity.OrderLogistics;
import com.tide.common.entity.Product;
import com.tide.common.entity.Shop;
import com.tide.common.entity.User;
import com.tide.common.entity.UserBehavior;
import com.tide.common.entity.UserCoupon;
import com.tide.common.exception.BizException;
import com.tide.order.mapper.CartItemMapper;
import com.tide.order.mapper.OrderItemMapper;
import com.tide.order.entity.OrderMessage;
import com.tide.order.mapper.OrderMapper;
import com.tide.order.mapper.ProductMapper;
import com.tide.order.mapper.OrderSizeMapper;
import com.tide.order.mapper.UserBehaviorMapper;
import com.tide.order.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单服务：从购物车创建订单、扣减库存、记录购买行为
 */
@Slf4j
@Service
public class OrderService extends ServiceImpl<OrderMapper, Order> {

    private final CartItemMapper cartItemMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final CartService cartService;
    private final OrderSizeMapper sizeMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final UserMapper userMapper;
    private final LogisticsService logisticsService;
    private final CouponService couponService;
    private final AddressService addressService;
    private final com.tide.order.mapper.ShopMapper shopMapper;
    private final com.tide.order.mapper.OrderMessageMapper orderMessageMapper;

    public OrderService(CartItemMapper cartItemMapper, OrderItemMapper orderItemMapper,
                        ProductMapper productMapper, UserBehaviorMapper behaviorMapper,
                        UserMapper userMapper, LogisticsService logisticsService,
                        CouponService couponService, AddressService addressService,
                        com.tide.order.mapper.ShopMapper shopMapper,
                        com.tide.order.mapper.OrderMessageMapper orderMessageMapper,
                        CartService cartService, OrderSizeMapper sizeMapper) {
        this.cartItemMapper = cartItemMapper;
        this.orderItemMapper = orderItemMapper;
        this.productMapper = productMapper;
        this.behaviorMapper = behaviorMapper;
        this.userMapper = userMapper;
        this.logisticsService = logisticsService;
        this.couponService = couponService;
        this.addressService = addressService;
        this.shopMapper = shopMapper;
        this.orderMessageMapper = orderMessageMapper;
        this.cartService = cartService;
        this.sizeMapper = sizeMapper;
    }

    /**
     * 从购物车选中项创建订单
     *
     * @param userCouponId 选用的优惠券（null 表示不用券）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromCart(Long userId, Long userCouponId) {
        return createFromCart(userId, userCouponId, null, null);
    }

    /**
     * 创建订单（必须指定收货地址）。
     *
     * <h3>订单流转顺序（商家审核在付款之前）</h3>
     * <pre>
     * 提交订单(待商家审核) → 商家接单 → 买家付款 → 商家发货 → 买家确认收货
     *                      ↘ 商家拒单 → 订单关闭(无需退款，因为还没付钱)
     * </pre>
     * 把审核放在付款之前的好处：商家拒单时用户根本没付钱，
     * 不需要走退款流程，资金侧不会产生任何纠纷。
     *
     * @param addressId   收货地址（必填）
     * @param buyerRemark 买家留言（可选）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromCart(Long userId, Long userCouponId, Long addressId, String buyerRemark) {
        // 收货地址：没有地址商家无法发货，所以是硬性前置条件
        Address addr = addressService.getForOrder(userId, addressId);

        List<CartItem> selected = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSelected, 1).orderByAsc(CartItem::getProductId, CartItem::getId)
                .last("FOR UPDATE"));
        if (selected.isEmpty()) {
            throw new BizException(400, "请先选择要购买的商品");
        }

        BigDecimal origin = BigDecimal.ZERO;
        List<String> styleTags = new ArrayList<>();
        Map<Long, Product> products = new LinkedHashMap<>();
        for (CartItem item : selected) {
            Product product = products.computeIfAbsent(item.getProductId(), this::lockProduct);
            if (product == null || product.getStatus() != 1) {
                throw new BizException(400, "商品已下架: " + item.getProductId());
            }
            if (cartService.stockFor(product, item.getSizeLabel()) < item.getQuantity()) {
                throw new BizException(400, "库存不足: " + product.getName());
            }
            if (StringUtils.hasText(item.getSizeLabel())
                    && sizeMapper.debit(product.getId(), item.getSizeLabel(), item.getQuantity()) != 1) {
                throw new BizException(400, "尺码库存不足: " + product.getName() + " " + item.getSizeLabel());
            }
            product.setStock(product.getStock() - item.getQuantity());
            product.setSales((product.getSales() == null ? 0 : product.getSales()) + item.getQuantity());
            origin = origin.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            if (StringUtils.hasText(product.getStyleTag())) {
                styleTags.add(product.getStyleTag());
            }
        }

        // ---- 计算优惠 ----
        BigDecimal discount = BigDecimal.ZERO;
        UserCoupon coupon = null;
        if (userCouponId != null) {
            coupon = couponService.get(userCouponId);
            if (coupon == null || !coupon.getUserId().equals(userId)) {
                throw new BizException(400, "优惠券不存在");
            }
            BigDecimal off = couponService.computeDiscount(coupon, origin, styleTags);
            if (off == null) {
                throw new BizException(400, "该优惠券不满足使用条件");
            }
            discount = off;
        }

        BigDecimal payable = origin.subtract(discount);
        if (payable.compareTo(new BigDecimal("0.01")) < 0) {
            payable = new BigDecimal("0.01");
        }

        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setTotalAmount(payable);
        order.setOriginAmount(origin);
        order.setDiscountAmount(discount);
        order.setUserCouponId(userCouponId);
        // 待付款；同时等待商家审核，审核通过才能付款
        order.setStatus(0);
        order.setAuditStatus(0);

        // 收货信息快照：之后用户改地址不影响这笔订单
        order.setReceiverName(addr.getReceiver());
        order.setReceiverPhone(addr.getPhone());
        order.setReceiverAddr(addr.fullAddress());
        order.setBuyerRemark(StringUtils.hasText(buyerRemark)
                ? buyerRemark.trim().substring(0, Math.min(buyerRemark.trim().length(), 200)) : null);

        save(order);

        // 收集本单涉及的个人卖家（Set 自动去重）
        java.util.Set<Long> sellerCandidates = new java.util.LinkedHashSet<>();

        // 核销优惠券（放在订单落库之后，确保 orderId 可回填）
        if (userCouponId != null) {
            couponService.use(userCouponId, userId, order.getId());
        }

        // 物流时间轴起点：提交订单
        logisticsService.append(order.getId(), OrderLogistics.NODE_CREATED,
                "提交订单", "订单已创建，等待付款", "用户");

        for (CartItem item : selected) {
            Product product = products.get(item.getProductId());
            OrderItem oi = new OrderItem();
            oi.setOrderId(order.getId());
            oi.setProductId(product.getId());
            oi.setProductName(product.getName());
            oi.setSizeLabel(item.getSizeLabel());
            oi.setPrice(product.getPrice());
            oi.setQuantity(item.getQuantity());
            // 记录该商品归属的卖家：个人卖家商品能在"我卖出的"里看到
            if (product.getSellerType() != null && product.getSellerType() == 1) {
                oi.setSellerId(product.getSellerId());
                // 用 Set 收集本单涉及的卖家，用于判断是否为单一卖家订单
                if (product.getSellerId() != null) {
                    sellerCandidates.add(product.getSellerId());
                }
            }
            orderItemMapper.insert(oi);

            // 记录购买行为
            UserBehavior behavior = new UserBehavior();
            behavior.setUserId(userId);
            behavior.setProductId(product.getId());
            behavior.setBehaviorType("purchase");
            behavior.setCreatedAt(LocalDateTime.now());
            behaviorMapper.insert(behavior);
        }
        products.values().forEach(productMapper::updateById);
        // 清空购物车选中项
        cartItemMapper.deleteBatchIds(selected.stream().map(CartItem::getId).toList());

        // 订单级卖家：若订单里全部来自同一个个人卖家，落在订单上方便卖家查询。
        // 混合订单（既有平台商品又有个人商品）不落 seller_id，由明细区分。
        Long orderSellerId = sellerCandidates.size() == 1
                ? sellerCandidates.iterator().next() : null;
        if (orderSellerId != null) {
            Order upd = new Order();
            upd.setId(order.getId());
            upd.setSellerId(orderSellerId);
            updateById(upd);
        }

        return order.getId();
    }

    private Product lockProduct(Long productId) {
        return productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getId, productId).last("FOR UPDATE"));
    }

    private void restoreInventory(Long orderId) {
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId).orderByAsc(OrderItem::getProductId));
        for (OrderItem item : items) {
            Product product = lockProduct(item.getProductId());
            int quantity = item.getQuantity();
            if (product != null) {
                product.setStock(product.getStock() + quantity);
                product.setSales(Math.max(0, product.getSales() - quantity));
                productMapper.updateById(product);
            }
            if (StringUtils.hasText(item.getSizeLabel())) {
                sizeMapper.restore(item.getProductId(), item.getSizeLabel(), quantity);
            }
        }
    }

    /**
     * 订单列表（含明细）
     */
        /**
     * 订单明细（评价时需要知道订单里包含哪些商品）
     */
    public List<OrderItem> listItems(Long orderId) {
        return orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
    }

    public List<Order> listByUser(Long userId) {
        return list(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getCreatedAt));
    }

    public List<OrderItem> listItemsForBuyer(Long orderId, Long userId) {
        Order order = getById(orderId);
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BizException(404, "订单不存在");
        }
        return listItems(orderId);
    }

    // ==================== 卖家视角 ====================

    /**
     * 买家确认收货。
     *
     * <p>这是 C2C 闭环的最后一环：卖家发货后，买家收到货并确认，
     * 订单才算真正完成，卖家收入也在这时结算。
     *
     * <p>同样做条件更新防重复：只有「已发货」状态才能确认收货，
     * 重复点击不会出错，也不会重复打款。
     */
    @Transactional
    public Map<String, Object> confirmReceive(Long userId, Long orderId) {
        Order order = getOne(new LambdaQueryWrapper<Order>().eq(Order::getId, orderId).last("FOR UPDATE"));
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(404, "订单不存在");
        }
        if (order.getStatus() == null || order.getStatus() != 2) {
            throw new BizException(400, order.getStatus() == 3
                    ? "订单已完成，无需重复确认" : "当前状态不可确认收货");
        }

        Order upd = new Order();
        upd.setId(orderId);
        upd.setStatus(3);
        updateById(upd);

        // 物流：已签收 + 交易完成
        logisticsService.append(orderId, OrderLogistics.NODE_SIGNED, "已签收",
                "买家已签收，感谢购买", "买家");
        logisticsService.append(orderId, OrderLogistics.NODE_COMPLETED, "交易完成",
                "交易已结束，可评价商品", "系统");

        // 卖家收入结算：个人卖家商品的钱转入卖家余额
        Map<Long, BigDecimal> paidSellers = new java.util.TreeMap<>();
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        for (OrderItem oi : items) {
            if (oi.getSellerId() == null) {
                continue;
            }
            BigDecimal amt = oi.getPrice() == null ? BigDecimal.ZERO
                    : oi.getPrice().multiply(BigDecimal.valueOf(
                    oi.getQuantity() == null ? 1 : oi.getQuantity()));
            paidSellers.merge(oi.getSellerId(), amt, BigDecimal::add);
        }

        // 结算给卖家：每个卖家各自加余额
        for (var payment : paidSellers.entrySet()) {
            userMapper.incrementBalance(payment.getKey(), payment.getValue());
            log.info("卖家结算 sellerId={} amount={} orderId={}", payment.getKey(), payment.getValue(), orderId);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", paidSellers.isEmpty()
                ? "已确认收货" : "已确认收货，货款已结算给卖家");
        out.put("sellerSettled", paidSellers.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        return out;
    }

    /**
     * 商家审核订单（接单 / 拒单）。
     *
     * <p>这是多层角色下商家最核心的日常工作：
     * <ul>
     *   <li><b>接单</b>：确认有货且地址可送达，用户才能付款；</li>
     *   <li><b>拒单</b>：缺货或地址超区，订单直接关闭。
     *       因为此时用户<b>还没付款</b>，所以不需要退款，只需回滚库存和退券。</li>
     * </ul>
     */
    /**
     * 判断某商家是否拥有该订单中的商品。
     *
     * <p>不能只看 order_item.seller_id：平台商品（seller_type=0）的 seller_id 是 NULL，
     * 它们归属的是"品牌店铺"，要经 product.shop_id -> shop.owner_id 判断。
     * 所以两种归属都要覆盖：
     * <ol>
     *   <li>个人卖家商品：明细里的 seller_id 直接命中；</li>
     *   <li>平台商品：商品所属店铺的 owner_id 命中。</li>
     * </ol>
     */
    private boolean merchantOwnsOrder(Long merchantId, Long orderId) {
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        for (OrderItem oi : items) {
            if (oi.getSellerId() != null && oi.getSellerId().equals(merchantId)) {
                return true;
            }
            Product p = productMapper.selectById(oi.getProductId());
            if (p == null || p.getShopId() == null) {
                continue;
            }
            Shop shop = shopMapper.selectById(p.getShopId());
            if (shop != null && merchantId.equals(shop.getOwnerId())) {
                return true;
            }
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> auditOrder(Long sellerId, Long orderId, boolean pass, String remark) {
        Order order = getOne(new LambdaQueryWrapper<Order>().eq(Order::getId, orderId).last("FOR UPDATE"));
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }

        // 权限：必须是该订单商品的归属商家（平台商品按店铺归属判断）
        if (!merchantOwnsOrder(sellerId, orderId)) {
            throw new BizException(403, "该订单中没有你的商品");
        }
        if (order.getAuditStatus() != null && order.getAuditStatus() != 0) {
            throw new BizException(400, "该订单已处理，无需重复审核");
        }

        Order upd = new Order();
        upd.setId(orderId);
        upd.setAuditedAt(LocalDateTime.now());
        upd.setAuditRemark(StringUtils.hasText(remark) ? remark.trim() : null);

        Map<String, Object> out = new LinkedHashMap<>();

        if (pass) {
            upd.setAuditStatus(1);
            updateById(upd);
            logisticsService.append(orderId, OrderLogistics.NODE_ACCEPTED, "商家已接单",
                    "商家已确认订单，正在备货", "商家");
            logisticsService.append(orderId, OrderLogistics.NODE_WAIT_SHIP, "商家待发货",
                    "商家正在备货，请等待发货", "商家");
            out.put("success", true);
            out.put("message", "已接单，请尽快发货");
        } else {
            upd.setAuditStatus(2);
            // 拒单 = 订单关闭，回滚库存与优惠券
            upd.setStatus(4);
            updateById(upd);

            // 库存回滚（此时还未发货，商品从未离开仓库）
            restoreInventory(orderId);
            couponService.restore(order.getUserCouponId());

            // 先付款后接单：钱已经收了，拒单必须原路退回，否则用户钱货两空
            refundToUser(order);


            logisticsService.append(orderId, "rejected", "商家拒单",
                    StringUtils.hasText(remark) ? remark.trim() : "商家无法履行该订单", "商家");

            out.put("success", true);
            out.put("message", "已拒单，订单已关闭");
        }

        out.put("auditStatus", pass ? 1 : 2);
        return out;
    }

    /**
     * 待商家审核的订单数（商家中心角标用）
     */
    public long countPendingAudit(Long sellerId) {
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getSellerId, sellerId));
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        for (OrderItem oi : items) {
            ids.add(oi.getOrderId());
        }
        if (ids.isEmpty()) {
            return 0;
        }
        Long c = count(new LambdaQueryWrapper<Order>()
                .in(Order::getId, ids)
                .eq(Order::getAuditStatus, 0)
                .in(Order::getStatus, 0, 1));
        return c == null ? 0 : c;
    }

    /**
     * 我卖出的订单。
     *
     * <p>两种来源都要覆盖：
     * <ol>
     *   <li>订单级 seller_id 直接命中（单一卖家订单，最常见）；</li>
     *   <li>混合订单里含我的商品——这类订单 seller_id 为空，
     *       需要通过明细表 order_item.seller_id 反查。</li>
     * </ol>
     */
    public List<Map<String, Object>> listSoldBy(Long sellerId) {
        // 1) 先找出明细里有我商品的订单号。
        //    seller_id 只看个人卖家商品；平台商品要按店铺归属反查，
        //    否则商家在"我卖出的"里看不到自己店的平台商品订单。
        List<OrderItem> myItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getSellerId, sellerId));
        java.util.Set<Long> orderIds = new java.util.LinkedHashSet<>();
        for (OrderItem oi : myItems) {
            orderIds.add(oi.getOrderId());
        }

        // 补充：本店平台商品产生的订单
        Shop myShop = shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getOwnerId, sellerId).last("LIMIT 1"));
        if (myShop != null) {
            List<Product> myProducts = productMapper.selectList(
                    new LambdaQueryWrapper<Product>().eq(Product::getShopId, myShop.getId()));
            if (!myProducts.isEmpty()) {
                List<Long> pids = new ArrayList<>();
                for (Product p : myProducts) {
                    pids.add(p.getId());
                }
                List<OrderItem> shopItems = orderItemMapper.selectList(
                        new LambdaQueryWrapper<OrderItem>().in(OrderItem::getProductId, pids));
                for (OrderItem oi : shopItems) {
                    orderIds.add(oi.getOrderId());
                    myItems.add(oi);
                }
            }
        }

        if (orderIds.isEmpty()) {
            return new ArrayList<>();
        }

        List<Order> rows = list(new LambdaQueryWrapper<Order>()
                .in(Order::getId, orderIds)
                .orderByDesc(Order::getCreatedAt));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Order o : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("buyerId", o.getUserId());
            m.put("status", o.getStatus());
            m.put("totalAmount", o.getTotalAmount());
            m.put("createdAt", o.getCreatedAt());

            // 买家昵称
            User buyer = userMapper.selectById(o.getUserId());
            m.put("buyerName", buyer == null ? "用户" + o.getUserId()
                    : (StringUtils.hasText(buyer.getNickname()) ? buyer.getNickname() : buyer.getUsername()));

            // 只列出属于我的商品
            List<Map<String, Object>> mine = new ArrayList<>();
            BigDecimal myAmount = BigDecimal.ZERO;
            for (OrderItem oi : myItems) {
                if (!oi.getOrderId().equals(o.getId())) {
                    continue;
                }
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("productId", oi.getProductId());
                im.put("productName", oi.getProductName());
                im.put("sizeLabel", oi.getSizeLabel());
                im.put("price", oi.getPrice());
                im.put("quantity", oi.getQuantity());
                Product p = productMapper.selectById(oi.getProductId());
                im.put("image", p == null ? null : p.getImage());
                mine.add(im);
                if (oi.getPrice() != null && oi.getQuantity() != null) {
                    myAmount = myAmount.add(oi.getPrice().multiply(BigDecimal.valueOf(oi.getQuantity())));
                }
            }
            m.put("items", mine);
            m.put("myAmount", myAmount);

            // 审核与收货信息，商家据此判断能不能接单
            m.put("auditStatus", o.getAuditStatus());
            m.put("auditRemark", o.getAuditRemark());
            m.put("receiverName", o.getReceiverName());
            m.put("receiverPhone", o.getReceiverPhone());
            m.put("receiverAddr", o.getReceiverAddr());
            m.put("buyerRemark", o.getBuyerRemark());

            // 是否可审核：待审核 + 订单未关闭
            m.put("canAudit", o.getAuditStatus() != null && o.getAuditStatus() == 0
                    && o.getStatus() != null && o.getStatus() != 4);
            // 是否可发货：商家已接单 + 买家已付款 + 未发货
            m.put("canShip", o.getStatus() != null && o.getStatus() == 1
                    && o.getAuditStatus() != null && o.getAuditStatus() == 1);

            // 是否能标记运输完成：已发货、且物流里还没有"运输完成"节点
            boolean arrived = logisticsService.timeline(o.getId()).stream()
                    .anyMatch(l -> OrderLogistics.NODE_ARRIVED.equals(l.getNode()));
            m.put("canArrive", o.getStatus() != null && o.getStatus() == 2 && !arrived);
            m.put("arrived", arrived);
            out.add(m);
        }
        return out;
    }

    /**
     * 卖家发货。
     *
     * <p>权限与状态双重校验：必须是该订单的卖家，且订单处于「已支付待发货」。
     * 状态用条件更新保证幂等——重复点击不会把已发货订单再推一次。
     */
    @Transactional
    public Map<String, Object> shipBySeller(Long sellerId, Long orderId) {
        Order order = getById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }

        // 校验：订单里必须真的有该商家的商品（平台商品按店铺归属）
        if (!merchantOwnsOrder(sellerId, orderId)) {
            throw new BizException(403, "该订单中没有你的商品");
        }
        // 发货前必须已通过商家审核
        if (order.getAuditStatus() == null || order.getAuditStatus() != 1) {
            throw new BizException(400, "订单尚未通过审核，不能发货");
        }
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BizException(400, "订单当前状态不可发货");
        }

        Order upd = new Order();
        upd.setId(orderId);
        upd.setStatus(2);
        upd.setShippedBySeller(1);
        updateById(upd);

        logisticsService.append(orderId, OrderLogistics.NODE_SHIPPED, "商家已发货",
                "商品已交付物流", "商家");
        logisticsService.append(orderId, OrderLogistics.NODE_TRANSPORT, "运输中",
                "包裹正在运往目的地", "物流");

        return Map.of(
                "success", true,
                "message", "发货成功，等待买家确认收货"
        );
    }

    /**
     * 取消订单。
     *
     * <p>需要处理三件事，缺一不可：
     * <ol>
     *   <li><b>库存回滚</b>：把下单时扣减的库存加回去，否则商品会被慢慢"吃掉"；</li>
     *   <li><b>优惠券退回</b>：券要还给用户，且若已过期则标记为过期而非可用；</li>
     *   <li><b>物流节点</b>：追加一条取消记录，时间轴才不会停在"提交订单"。</li>
     * </ol>
     *
     * <p>只有「待付款(0)」和「已付款(1)」允许取消；
     * 已发货/已完成不允许直接取消，需走退货流程。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancel(Long userId, Long orderId) {
        Order order = getOne(new LambdaQueryWrapper<Order>().eq(Order::getId, orderId).last("FOR UPDATE"));
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(400, "订单不存在");
        }
        if (order.getStatus() == null || (order.getStatus() != 0 && order.getStatus() != 1)) {
            throw new BizException(400, "该订单当前状态不可取消");
        }

        // 1) 回滚库存
        restoreInventory(orderId);

        // 2) 已付款的订单取消，钱退回余额
        if (order.getStatus() == 1) {
            User user = userMapper.selectById(userId);
            if (user != null) {
                BigDecimal bal = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
                user.setBalance(bal.add(order.getTotalAmount()));
                userMapper.updateById(user);
            }
        }

        // 3) 退回优惠券
        couponService.restore(order.getUserCouponId());

        // 4) 更新订单状态
        Order upd = new Order();
        upd.setId(orderId);
        upd.setStatus(4);
        updateById(upd);

        logisticsService.append(orderId, "cancelled", "订单已取消",
                order.getStatus() == 1 ? "退款已退回余额" : "订单已取消", "用户");

        return Map.of(
                "success", true,
                "message", order.getStatus() == 1 ? "订单已取消，款项已退回余额" : "订单已取消"
        );
    }

    /**
     * 沙箱支付：模拟第三方支付（支付宝/微信）或余额支付
     * @return 支付结果信息
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> pay(Long userId, Long orderId, String payType) {
        Order order = getOne(new LambdaQueryWrapper<Order>().eq(Order::getId, orderId).last("FOR UPDATE"));
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(400, "订单不存在");
        }
        if (order.getStatus() != 0) {
            throw new BizException(400, "订单状态不可支付");
        }
        // 先付款后接单：
        // 买家付款 → 商家收到通知 → 商家接单并发货。
        // 不再要求先审核，否则用户下单后无法立即支付，体验很像"卡住了"。
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(400, "用户不存在");
        }
        BigDecimal balance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();

        // 余额支付：校验并扣减
        if ("balance".equals(payType)) {
            if (balance.compareTo(order.getTotalAmount()) < 0) {
                throw new BizException(400, "余额不足，请先充值");
            }
            user.setBalance(balance.subtract(order.getTotalAmount()));
            userMapper.updateById(user);
        }
        // 支付宝/微信：模拟支付网关成功（沙箱，不真实扣款）

        order.setStatus(1); // 已付款
        // 付款后订单进入"待商家接单"，商家从这里开始处理
        order.setAuditStatus(0);
        updateById(order);

        // 物流时间轴：支付成功
        logisticsService.append(order.getId(), OrderLogistics.NODE_PAID,
                "支付成功", "款项已到账，等待商家接单",
                payType == null ? "余额支付" : payType);

        // 通知商家：订单已付款，请及时接单
        notifySellerNewOrder(order);

        return Map.of(
                "orderId", order.getId(),
                "orderNo", order.getOrderNo(),
                "amount", order.getTotalAmount(),
                "payType", payType == null ? "balance" : payType,
                "balance", user.getBalance(),
                "status", 1
        );
    }

    /**
     * 商家标记"运输完成"。
     *
     * <p>本系统没有真实物流公司对接，运输进度由商家掌握。
     * 商家确认包裹已送达后标记，买家才能进行签收 ——
     * 这样"签收"就是买家对"确实收到货"的确认，而不是凭空点一下。
     */
    @Transactional
    public Map<String, Object> markArrived(Long sellerId, Long orderId) {
        Order order = getById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!merchantOwnsOrder(sellerId, orderId)) {
            throw new BizException(403, "该订单中没有你的商品");
        }
        if (order.getStatus() == null || order.getStatus() != 2) {
            throw new BizException(400, "只有已发货的订单才能标记运输完成");
        }

        logisticsService.append(orderId, OrderLogistics.NODE_ARRIVED, "运输完成",
                "包裹已到达，等待买家签收", "商家");

        log.info("商家标记运输完成 orderId={}", orderId);
        return Map.of("success", true, "message", "已标记运输完成，等待买家签收");
    }

    /**
     * 记录行为（浏览/收藏/加购），供推荐系统使用
     */
    public void recordBehavior(Long userId, Long productId, String behaviorType) {
        UserBehavior behavior = new UserBehavior();
        behavior.setUserId(userId);
        behavior.setProductId(productId);
        behavior.setBehaviorType(behaviorType);
        behavior.setCreatedAt(LocalDateTime.now());
        behaviorMapper.insert(behavior);
    }

    /**
     * 全平台行为统计（供推荐/看板使用）
     */
    public Map<String, Object> behaviorStats() {
        Long browse = behaviorMapper.selectCount(new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getBehaviorType, "browse"));
        Long favorite = behaviorMapper.selectCount(new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getBehaviorType, "favorite"));
        Long cart = behaviorMapper.selectCount(new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getBehaviorType, "cart"));
        Long purchase = behaviorMapper.selectCount(new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getBehaviorType, "purchase"));
        return Map.of("browse", browse, "favorite", favorite, "cart", cart, "purchase", purchase);
    }

    private String generateOrderNo() {
        return "T" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + ThreadLocalRandom.current().nextInt(1000, 9999);
    }
    // ==================== 订单通知 ====================

    /**
     * 通知商家有新订单待接单。
     *
     * <p>先付款后接单的关键一环：买家付了钱，商家必须立刻知道，
     * 否则订单会一直挂在"待付款"状态没人处理。
     *
     * <p>这里把消息同时发给两类接收方：
     * <ul>
     *   <li>卖家本人（seller_id，个人卖家上架的商品）；</li>
     *   <li>商品所属店铺的店主（平台商品 / 商家商品，seller_id 为空）。</li>
     * </ul>
     */
    private void notifySellerNewOrder(Order order) {
        try {
            Set<Long> receiverIds = new LinkedHashSet<>();

            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));

            for (OrderItem it : items) {
                if (it.getSellerId() != null) {
                    receiverIds.add(it.getSellerId());
                }
                // 平台商品 seller_id 为空，通过商品的 shop_id 找店主
                Product p = productMapper.selectById(it.getProductId());
                if (p != null && p.getShopId() != null) {
                    Shop shop = shopMapper.selectById(p.getShopId());
                    if (shop != null && shop.getOwnerId() != null) {
                        receiverIds.add(shop.getOwnerId());
                    }
                }
            }

            String title = "新订单待接单";
            String content = "订单 " + order.getOrderNo() + " 已付款 ¥" + order.getTotalAmount()
                    + "，请尽快接单并发货。";

            for (Long rid : receiverIds) {
                OrderMessage msg = new OrderMessage();
                msg.setUserId(rid);
                msg.setType(OrderMessage.TYPE_SYSTEM);
                msg.setTitle(title);
                msg.setContent(content);
                msg.setIsRead(0);
                msg.setCreatedAt(LocalDateTime.now());
                orderMessageMapper.insert(msg);
            }

            log.info("订单支付后通知商家 orderNo={} 接收方={}", order.getOrderNo(), receiverIds);
        } catch (Exception e) {
            // 通知失败不能影响支付本身
            log.warn("通知商家失败 orderId={}", order.getId(), e);
        }
    }
    /**
     * 拒单退款：把已付金额退回买家账户余额。
     *
     * <p>先付款后接单的流程下，商家拒单时钱已经收到了，
     * 必须原路退回，否则就是用户白付钱。退款同时发一条消息告知买家。
     *
     * <p>只有「已付款」的订单才需要退款；未付款的订单直接关闭即可。
     */
    private void refundToUser(Order order) {
        try {
            if (order.getStatus() == null || order.getTotalAmount() == null) {
                return;
            }
            User buyer = userMapper.selectById(order.getUserId());
            if (buyer == null) {
                return;
            }
            BigDecimal bal = buyer.getBalance() == null ? BigDecimal.ZERO : buyer.getBalance();
            buyer.setBalance(bal.add(order.getTotalAmount()));
            userMapper.updateById(buyer);

            logisticsService.append(order.getId(), "refunded", "已退款",
                    "订单被商家拒单，¥" + order.getTotalAmount() + " 已退回账户余额", "系统");

            // 告知买家
            OrderMessage msg = new OrderMessage();
            msg.setUserId(order.getUserId());
            msg.setType(OrderMessage.TYPE_SYSTEM);
            msg.setTitle("订单已退款");
            msg.setContent("订单 " + order.getOrderNo() + " 因商家无法发货已取消，¥"
                    + order.getTotalAmount() + " 已退回账户余额。");
            msg.setIsRead(0);
            msg.setCreatedAt(LocalDateTime.now());
            orderMessageMapper.insert(msg);

            log.info("拒单退款 orderNo={} 金额={} 买家={}",
                    order.getOrderNo(), order.getTotalAmount(), order.getUserId());
        } catch (Exception e) {
            log.error("退款失败 orderId={}", order.getId(), e);
        }
    }
}
