package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开店申请。
 *
 * 普通用户提交 -> 管理员审核 -> 通过后建店并把角色升级为商家(role=2)。
 */
@Data
@TableName("t_shop_apply")
public class ShopApply {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String shopName;

    private String shopDesc;

    private String contactPhone;

    private String location;

    /** 0待审核 1已通过 2已拒绝 */
    private Integer status;

    private String rejectReason;

    /** 通过后生成的店铺 id */
    private Long shopId;

    private LocalDateTime createdAt;

    private LocalDateTime auditedAt;
}