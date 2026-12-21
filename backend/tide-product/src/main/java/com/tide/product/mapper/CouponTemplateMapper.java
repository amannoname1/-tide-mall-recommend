package com.tide.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.CouponTemplate;
import org.apache.ibatis.annotations.Mapper;

/**
 * 券模板 Mapper（商家发券用）。
 *
 * 商家发的券写在这里，通过 issuer_type=1 + shop_id 标记归属，
 * 用户领取/核销仍然走 tide-order 的 CouponService。
 */
@Mapper
public interface CouponTemplateMapper extends BaseMapper<CouponTemplate> {
}