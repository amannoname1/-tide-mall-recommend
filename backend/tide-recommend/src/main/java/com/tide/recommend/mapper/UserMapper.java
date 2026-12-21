package com.tide.recommend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
