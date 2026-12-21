package com.tide.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;
import java.math.BigDecimal;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Update("UPDATE t_user SET balance=COALESCE(balance,0)+#{amount} WHERE id=#{id}")
    void incrementBalance(Long id, BigDecimal amount);
}
