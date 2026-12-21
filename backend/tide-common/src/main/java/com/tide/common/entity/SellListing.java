package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 卖家挂单（卖盘）。
 *
 * <p>仿得物交易模型：卖家声明"我以 X 元出售某商品"，
 * 买家可直接按最低挂单价购买，也可挂出求购价等待撮合。
 */
@Data
@TableName("t_sell_listing")
public class SellListing {

    /** 在售 */
    public static final int ON_SALE = 1;
    /** 已成交 */
    public static final int SOLD = 0;
    /** 已撤单 */
    public static final int CANCELLED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long sellerId;

    private BigDecimal price;

    private Integer quantity;

    private Integer status;

    private LocalDateTime createdAt;
}