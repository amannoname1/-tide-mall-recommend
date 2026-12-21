package com.tide.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.Shop;
import org.apache.ibatis.annotations.Mapper;

/**
 * 店铺 Mapper（订单服务用）。
 *
 * 订单需要判断商品归属哪个店铺的商家，所以这里要能查店铺。
 */
@Mapper
public interface ShopMapper extends BaseMapper<Shop> {
}