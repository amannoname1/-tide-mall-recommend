package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 企业 / 品牌方。
 *
 * <p>入驻平台的品牌主体，如 Nike、Jordan、Adidas。
 * 企业账号（t_user.role = 3）通过 enterpriseId 关联到这里。
 *
 * <p>企业承担两类职责：
 * <ul>
 *   <li>发布并管理自己的官方商品；</li>
 *   <li>审核个人卖家提交的闲置物品 —— 品牌方最懂自己的货，
 *       能快速判断真假和品相，这是得物/验货宝类平台的核心机制。</li>
 * </ul>
 */
@Data
@TableName("t_enterprise")
public class Enterprise {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 企业全称，如 Jordan */
    private String name;

    /** 简称，如 AJ */
    private String shortName;

    private String logo;

    /** 品牌标签，如 运动 / 潮牌 */
    private String brandTag;

    private String description;

    /** 主营分类，决定它审核哪些品类的闲置 */
    private String mainCategory;

    /** 是否开启闲置审核业务：1 开启 0 关闭 */
    private Integer verifyEnabled;

    /** 1 正常 0 停用 */
    private Integer status;

    private LocalDateTime createdAt;
}