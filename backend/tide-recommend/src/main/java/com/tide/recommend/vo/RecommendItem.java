package com.tide.recommend.vo;

import com.tide.common.entity.Product;
import lombok.Data;

/**
 * 推荐结果对象：商品 + 推荐理由
 */
@Data
public class RecommendItem {

    private Product product;

    /** 推荐理由（可解释推荐） */
    private String reason;

    /** 综合评分 */
    private Double score;

    public RecommendItem() {
    }

    public RecommendItem(Product product, String reason, Double score) {
        this.product = product;
        this.reason = reason;
        this.score = score;
    }
}
