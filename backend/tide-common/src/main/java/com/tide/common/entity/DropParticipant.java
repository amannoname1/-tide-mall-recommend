package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_drop_participant")
public class DropParticipant {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long dropId;
    private Long userId;
    private Integer isWinner; // 0未中签 1已中签
    private LocalDateTime createdAt;
}
