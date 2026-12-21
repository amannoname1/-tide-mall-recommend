package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收货地址。
 *
 * 下单时必须选择地址，订单会把地址快照写入订单表，
 * 这样用户后续修改/删除地址不会影响历史订单的收货信息。
 */
@Data
@TableName("t_address")
public class Address {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String receiver;

    private String phone;

    private String province;

    private String city;

    private String district;

    /** 详细地址 */
    private String detail;

    /** 1 = 默认地址 */
    private Integer isDefault;

    private LocalDateTime createdAt;

    /** 完整地址串，方便展示 */
    public String fullAddress() {
        StringBuilder sb = new StringBuilder();
        if (province != null) sb.append(province);
        if (city != null) sb.append(city);
        if (district != null) sb.append(district);
        if (detail != null) sb.append(detail);
        return sb.toString();
    }
}