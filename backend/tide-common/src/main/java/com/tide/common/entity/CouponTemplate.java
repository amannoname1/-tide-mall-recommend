package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板（券的"款式"，可被多人领取）。
 *
 * <p>两层设计的第一层：管理员在这里配置活动，
 * 用户领取后会在 {@link UserCoupon} 生成一张属于自己的副本。
 */
@Data
@TableName("t_coupon_template")
public class CouponTemplate {

    /** 满减券 */
    public static final int TYPE_CASH = 1;
    /** 折扣券 */
    public static final int TYPE_DISCOUNT = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private Integer type;

    /** 使用门槛：订单满 threshold 才可用 */
    private BigDecimal threshold;

    /** 减免金额（满减券） */
    private BigDecimal amount;

    /** 折扣率，0.85 表示 85 折 */
    private BigDecimal discount;

    /** 折扣上限（折扣券专用） */
    private BigDecimal maxDiscount;

    /** 发行总量，0 = 不限量 */
    private Integer totalCount;

    private Integer issuedCount;

    /** 每人限领张数 */
    private Integer limitPerUser;

    /** 领取后有效天数 */
    private Integer validDays;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    /** 限定风格（逗号分隔），为空表示全场通用 */
    private String styleScope;

    private Integer status;

    private String description;

    /** 发放方：0 平台 1 商家 */
    private Integer issuerType;

    /** 发放店铺 id（issuerType=1 时有值） */
    private Long shopId;

    private LocalDateTime createdAt;
}