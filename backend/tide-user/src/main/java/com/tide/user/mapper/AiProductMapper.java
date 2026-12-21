package com.tide.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * AI 助手专用的商品检索 Mapper。
 * <p>
 * 为了让大模型的推荐"有据可依"，禁止模型凭空编造商品，
 * 而是先由本 Mapper 从真实库存中做关键词/风格召回，
 * 再把候选集注入 Prompt，让模型只负责组织话术与搭配建议（RAG 思路）。
 */
@Mapper
public interface AiProductMapper extends BaseMapper<Product> {

    /**
     * 按风格标签召回上架商品（销量倒序）
     */
    @Select("""
            SELECT * FROM t_product
            WHERE status = 1 AND style_tag = #{styleTag}
            ORDER BY sales DESC
            LIMIT #{limit}
            """)
    List<Product> selectByStyle(String styleTag, int limit);

    /**
     * 关键词模糊召回：命中商品名 / 副标题 / 描述 / 品类 / 风格
     */
    @Select("""
            SELECT * FROM t_product
            WHERE status = 1
              AND (name LIKE CONCAT('%', #{kw}, '%')
                OR subtitle LIKE CONCAT('%', #{kw}, '%')
                OR description LIKE CONCAT('%', #{kw}, '%')
                OR category LIKE CONCAT('%', #{kw}, '%')
                OR style_tag LIKE CONCAT('%', #{kw}, '%'))
            ORDER BY sales DESC
            LIMIT #{limit}
            """)
    List<Product> searchByKeyword(String kw, int limit);

    /**
     * 预算区间召回（价格在 [min, max] 之间）
     */
    @Select("""
            SELECT * FROM t_product
            WHERE status = 1 AND price BETWEEN #{min} AND #{max}
            ORDER BY sales DESC
            LIMIT #{limit}
            """)
    List<Product> selectByPriceRange(java.math.BigDecimal min, java.math.BigDecimal max, int limit);

    /**
     * 平台热销兜底召回
     */
    @Select("""
            SELECT * FROM t_product
            WHERE status = 1
            ORDER BY is_hot DESC, sales DESC
            LIMIT #{limit}
            """)
    List<Product> selectHot(int limit);
}