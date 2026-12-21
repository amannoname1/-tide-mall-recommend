package com.tide.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 好友申请。
 *
 * <p>状态机：0 待处理 → 1 已同意 / 2 已拒绝。
 * 双方互为好友的关系由 {@link Friend} 双向两条记录表示。
 */
@Data
@TableName("t_friend_request")
public class FriendRequest {

    /** 待处理 */
    public static final int PENDING = 0;
    /** 已同意 */
    public static final int ACCEPTED = 1;
    /** 已拒绝 */
    public static final int REJECTED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请人 */
    private Long fromUserId;

    /** 被申请人 */
    private Long toUserId;

    /** 申请附言 */
    private String message;

    /** 0待处理 1已同意 2已拒绝 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime handledAt;
}