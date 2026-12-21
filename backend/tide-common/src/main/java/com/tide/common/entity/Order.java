package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体
 */
@Data
@TableName("t_order")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    /** 0待付款 1已付款 2已发货 3已完成 4已取消 */
    private Integer status;

    private LocalDateTime createdAt;

    /** 优惠前金额（原价合计），用于展示"原价 XXX，优惠 YYY" */
    private BigDecimal originAmount;

    /** 优惠金额 */
    private BigDecimal discountAmount;

    /** 使用的用户券ID，null 表示未用券 */
    private Long userCouponId;

    /** 卖家 user_id：订单里含个人卖家商品时才有值，平台自营为 null */
    private Long sellerId;

    /** 1 = 卖家手动发货；0 = 平台发货 */
    private Integer shippedBySeller;

    // ---------- 收货信息（下单时快照，后续改地址不影响历史订单） ----------
    private String receiverName;

    private String receiverPhone;

    private String receiverAddr;

    /** 买家留言 */
    private String buyerRemark;

    /**
     * 商家审核状态：
     * 0 = 等待商家审核，1 = 商家已接单，2 = 商家拒单。
     *
     * <p>这是多层角色的关键：用户付款后不是直接发货，
     * 而是先由商家审核（确认真有货、地址可送达），
     * 审核通过才进入"待发货"。
     */
    private Integer auditStatus;

    private String auditRemark;

    private java.time.LocalDateTime auditedAt;
}
