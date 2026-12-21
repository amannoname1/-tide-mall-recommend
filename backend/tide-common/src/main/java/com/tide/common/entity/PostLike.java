package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 动态点赞记录。
 *
 * <p>唯一索引 (post_id, user_id) 保证同一用户只能点一次，
 * 取消点赞则删除该行，避免用「计数减一」造成负数。
 */
@Data
@TableName("t_post_like")
public class PostLike {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long postId;

    private Long userId;

    private LocalDateTime createdAt;
}