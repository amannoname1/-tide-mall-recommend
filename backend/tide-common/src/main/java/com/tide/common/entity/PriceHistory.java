package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 成交价格历史（价格走势的数据源）。
 */
@Data
@TableName("t_price_history")
public class PriceHistory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    /** 成交价 */
    private BigDecimal price;

    /** direct 直接购买 / matched 撮合成交 */
    private String source;

    private LocalDateTime createdAt;
}