package com.tide.order.vo;

import com.tide.common.entity.CartItem;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 购物车展示对象：携带商品信息
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CartItemVO extends CartItem {

    private String productName;

    private String productImage;

    private BigDecimal price;

    private Integer stock;

    private String styleTag;
}
