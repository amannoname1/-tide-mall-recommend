package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户券包中的一张券。
 *
 * <p>券面信息（名称、门槛、面额）在领取时<b>冗余复制</b>一份：
 * 券模板可能被管理员修改，但用户已领到的券应以领取时的面额为准，
 * 否则会出现"昨天领的减50今天变成减20"的问题。
 */
@Data
@TableName("t_user_coupon")
public class UserCoupon {

    /** 未使用 */
    public static final int UNUSED = 0;
    /** 已使用 */
    public static final int USED = 1;
    /** 已过期 */
    public static final int EXPIRED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long templateId;

    private String name;

    private Integer type;

    private BigDecimal threshold;

    private BigDecimal amount;

    private BigDecimal discount;

    private BigDecimal maxDiscount;

    private String styleScope;

    private Integer status;

    private LocalDateTime startAt;

    private LocalDateTime expireAt;

    private LocalDateTime usedAt;

    private Long orderId;

    private LocalDateTime createdAt;
}