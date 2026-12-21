package com.tide.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.PriceHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PriceHistoryMapper extends BaseMapper<PriceHistory> {
}