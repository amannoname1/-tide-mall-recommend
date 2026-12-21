package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 动态关联的商品。
 *
 * 一条穿搭动态可以挂多件商品，读者点任意一件直接跳商品详情，
 * 这是内容电商"种草到拔草"最短的路径。
 */
@Data
@TableName("t_post_product")
public class PostProduct {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long postId;

    private Long productId;

    private Integer sortOrder;
}