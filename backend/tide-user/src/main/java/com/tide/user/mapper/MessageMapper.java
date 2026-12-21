package com.tide.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.user.entity.Message;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {
}
