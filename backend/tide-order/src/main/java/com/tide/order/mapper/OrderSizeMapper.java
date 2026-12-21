package com.tide.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.ProductSize;
import org.apache.ibatis.annotations.Update;

public interface OrderSizeMapper extends BaseMapper<ProductSize> {
    @Update("UPDATE t_product_size SET stock=stock-#{quantity} WHERE product_id=#{productId} AND size_label=#{size} AND stock>=#{quantity}")
    int debit(Long productId, String size, int quantity);

    @Update("UPDATE t_product_size SET stock=COALESCE(stock,0)+#{quantity} WHERE product_id=#{productId} AND size_label=#{size}")
    void restore(Long productId, String size, int quantity);
}
