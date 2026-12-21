package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 商品尺码规格。
 *
 * <p>不同品类的关键尺寸不同：
 * 上衣看胸围/衣长/肩宽，裤装看腰围/臀围/裤长，鞋履只看脚长。
 * 因此字段大多允许为空，由品类决定哪些有意义。
 */
@Data
@TableName("t_product_size")
public class ProductSize {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    /** 尺码标签：S/M/L/XL 或 28/30/32 或 39/40/41 */
    private String sizeLabel;

    private Integer sortOrder;

    private Integer chest;

    private Integer waist;

    private Integer hip;

    /** 衣长 / 裤长 / 脚长(cm) */
    private Integer length;

    private Integer shoulder;

    private Integer heightMin;

    private Integer heightMax;

    private Integer weightMin;

    private Integer weightMax;

    private Integer stock;
}