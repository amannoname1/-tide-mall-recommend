package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价投票。
 *
 * <p>一个用户对一条评价只能投一票，(reviewId, userId) 唯一。
 * vote = 1 表示"有用"，-1 表示"没用"，没有记录表示没投过。
 *
 * <p>之所以不复用 t_review.helpful 单独计数：
 * 计数无法判断"这个人是不是已经投过"，会导致重复点击刷票。
 */
@Data
@TableName("t_review_vote")
public class ReviewVote {

    /** 有用 */
    public static final int USEFUL = 1;
    /** 没用 */
    public static final int USELESS = -1;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reviewId;

    private Long userId;

    /** 1 有用，-1 没用 */
    private Integer vote;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}