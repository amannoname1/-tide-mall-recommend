package com.tide.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.order.entity.OrderMessage;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderMessageMapper extends BaseMapper<OrderMessage> {
}