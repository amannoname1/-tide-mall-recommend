package com.tide.recommend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.Product;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {
}
