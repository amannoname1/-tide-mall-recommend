package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单物流轨迹节点。
 *
 * <p>每条记录代表时间轴上的一个节点（下单、支付、发货、运输、派送、签收、完成），
 * 按 {@code createdAt} 正序即为完整物流时间轴。
 */
@Data
@TableName("t_order_logistics")
public class OrderLogistics {

    /** 节点码 */
    public static final String NODE_CREATED    = "created";
    public static final String NODE_PAID       = "paid";
    public static final String NODE_SHIPPED    = "shipped";
    /** 商家待接单：买家已付款，等待商家处理 */
    public static final String NODE_WAIT_ACCEPT = "wait_accept";
    /** 商家已接单：商家确认接单，准备发货 */
    public static final String NODE_ACCEPTED    = "accepted";
    /** 商家待发货：商家已备货，等待交付物流 */
    public static final String NODE_WAIT_SHIP   = "wait_ship";
    /** 运输完成：商家标记物流结束，等待买家签收 */
    public static final String NODE_ARRIVED     = "arrived";
    public static final String NODE_TRANSPORT  = "transport";
    public static final String NODE_DELIVERING = "delivering";
    public static final String NODE_SIGNED     = "signed";
    public static final String NODE_COMPLETED  = "completed";

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String orderNo;

    private String node;

    private String title;

    private String description;

    private String operator;

    private LocalDateTime createdAt;
}