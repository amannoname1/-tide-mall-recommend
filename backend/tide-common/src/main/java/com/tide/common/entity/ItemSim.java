package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物品相似度（ItemCF 离线预计算结果）
 */
@Data
@TableName("t_item_sim")
public class ItemSim {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long itemId;

    private Long similarId;

    private BigDecimal score;

    private LocalDateTime updatedAt;
}