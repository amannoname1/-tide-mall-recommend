package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体
 */
@Data
@TableName("t_product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long brandId;

    private String name;

    private String subtitle;

    /** 风格标签：国潮/街头/机能/日系/复古/未来感/极简 */
    private String styleTag;

    private String category;

    private BigDecimal price;

    private BigDecimal originalPrice;

    private Integer stock;

    private Integer sales;

    private String image;

    private String description;

    private Integer isHot;

    private Integer status;

    private LocalDateTime createdAt;

    /**
     * 平均评分（冗余字段，评价写入时重算）。
     * 冗余的目的是避免商品列表/详情页每次都做聚合查询。
     */
    private BigDecimal ratingAvg;

    /** 评价数 */
    private Integer ratingCount;

    /** 上架人 user_id：个人卖家出售的商品才有值，平台商品为 null */
    private Long sellerId;

    /** 0 = 平台商品（管理员维护）；1 = 个人卖家上架 */
    private Integer sellerType;

    /** 成色：全新/仅试穿/九成新/八成新，个人商品才有 */
    private String conditionLevel;

    /** 个人商品是否已售出 */
    private Integer soldOut;

    /** 所属店铺 id */
    private Long shopId;

    /** 归属企业（品牌方） */
    private Long enterpriseId;

    /** 0 = 官方商品，1 = 个人闲置(经企业审核通过) */
    private Integer sourceType;
}
