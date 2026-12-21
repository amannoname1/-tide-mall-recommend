package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_drop")
public class Drop {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private String title;
    private Integer status; // 0未开始 1进行中 2已结束
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private LocalDateTime drawTime;
    private Integer totalStock;
    private Integer participantCount;
    private LocalDateTime createdAt;
}
