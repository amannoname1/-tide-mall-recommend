package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家活动（含限量发售抽签）。
 *
 * 限量发售不再由平台统一发起，而是每个商家为自己的商品办活动，
 * 这样多层角色才成立：管理员管平台 -> 商家管自己的营销 -> 用户参与。
 */
@Data
@TableName("t_shop_activity")
public class ShopActivity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long shopId;

    private String title;

    private String description;

    /** activity 普通活动 / drop 限量抽签 */
    private String actType;

    private Long productId;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    private Integer totalQty;

    private Integer joinedQty;

    private String cover;

    /** 1进行中 0已结束 */
    private Integer status;

    private LocalDateTime createdAt;
}