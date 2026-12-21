package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 店铺（商家）。
 *
 * <p>两类店铺共用一张表：
 * <ul>
 *   <li>shopType = 0：品牌旗舰店，由平台维护；</li>
 *   <li>shopType = 1：个人卖家店，ownerId 指向 user。</li>
 * </ul>
 * 商品通过 shop_id 归属店铺，点进店铺能看到该店全部商品。
 */
@Data
@TableName("t_shop")
public class Shop {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String logo;

    private String banner;

    private String description;

    /** 0 品牌旗舰店 / 1 个人卖家店 */
    private Integer shopType;

    /** 店主（商家）的 user_id，role=2 */
    private Long ownerId;

    /** 所属企业（品牌方） */
    private Long enterpriseId;

    /** 店主显示名 */
    private String ownerName;

    /** 联系电话 */
    private String contactPhone;

    private Integer productCount;

    private Integer followerCount;

    private BigDecimal ratingAvg;

    private Integer foundedYear;

    private String location;

    private Integer status;

    private LocalDateTime createdAt;
}