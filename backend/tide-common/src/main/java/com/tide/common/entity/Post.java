package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 晒物动态（社区内容）。
 *
 * <p>关联商品可空：允许纯穿搭分享，不强绑商品。
 * 绑定商品的动态会成为推荐系统的新信号来源（发布/点赞/评论都记为行为）。
 */
@Data
@TableName("t_post")
public class Post {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 关联商品，可为空 */
    private Long productId;

    private String title;

    private String content;

    /** 图片URL，逗号分隔 */
    private String images;

    private String styleTag;

    /** 社区内容分类：ootd 每日穿搭 / guide 教程 / haul 开箱 / review 推荐 / mix 配色 */
    private String postCate;

    private Integer likeCount;

    private Integer commentCount;

    private Integer viewCount;

    /** 1正常 0隐藏 */
    private Integer status;

    /** 媒体类型：image / video */
    private String mediaType;

    /** 视频地址（mediaType=video 时使用） */
    private String videoUrl;

    /** 视频封面图 */
    private String videoCover;

    /** 宽高比：瀑布流布局用，避免图片加载时页面跳动 */
    private java.math.BigDecimal aspectRatio;

    private LocalDateTime createdAt;
}