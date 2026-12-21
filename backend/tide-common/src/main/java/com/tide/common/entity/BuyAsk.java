package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 买家求购出价（买盘）。
 *
 * <p>这是得物最具特色的机制：买家不是"看到标价直接买"，
 * 而是可以挂出自己的心理价位，等待卖家接单。
 * 撮合规则见 {@code TradeMatchService}。
 */
@Data
@TableName("t_buy_ask")
public class BuyAsk {

    /** 待撮合 */
    public static final int PENDING = 0;
    /** 已成交 */
    public static final int MATCHED = 1;
    /** 已取消 */
    public static final int CANCELLED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long buyerId;

    /** 出价 */
    private BigDecimal price;

    private Integer quantity;

    private Integer status;

    private Long matchedOrderId;

    private Long matchedListingId;

    private LocalDateTime createdAt;

    private LocalDateTime matchedAt;
}