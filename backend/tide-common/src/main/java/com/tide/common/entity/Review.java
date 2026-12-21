package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品评价。
 *
 * <p>评价必须绑定真实订单（{@code orderId}），
 * 并通过唯一索引 (user_id, order_id, product_id) 保证
 * "一个订单里的同一件商品只能评价一次"，防止刷评。
 */
@Data
@TableName("t_review")
public class Review {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long userId;

    private Long orderId;

    /** 1-5 星 */
    private Integer rating;

    private String content;

    /** 晒图 URL，逗号分隔 */
    private String images;

    private String styleTag;

    private String reply;

    private LocalDateTime replyAt;

    private Integer helpful;

    /** 没用票数 */
    private Integer unhelpful;

    /** 历史票数基线（引入投票表前的票数），null 表示未锁定 */
    private Integer baseHelpful;

    /** 历史没用票数基线 */
    private Integer baseUnhelpful;

    private LocalDateTime createdAt;
}