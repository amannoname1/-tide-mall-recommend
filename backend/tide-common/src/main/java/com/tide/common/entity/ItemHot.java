package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品热度分（含时间衰减）
 */
@Data
@TableName("t_item_hot")
public class ItemHot {

    @TableId
    private Long itemId;

    private BigDecimal hotScore;

    private LocalDateTime updatedAt;
}