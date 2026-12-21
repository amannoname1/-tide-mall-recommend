package com.tide.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单服务侧的精简消息实体。
 *
 * <p>为什么订单服务要自己定义一份：
 * 发消息需要跨服务调用 tide-user，用 Feign 会让下单链路多一次网络往返，
 * 而订单通知本身又不能丢。这里直接复用同一张 t_message 表写入，
 * 由 tide-user 的消息中心统一读取展示，简单且不会失败。
 *
 * <p>字段与 tide-user 的 Message 完全对齐。
 */
@Data
@TableName("t_message")
public class OrderMessage {

    /** 系统通知 */
    public static final int TYPE_SYSTEM = 0;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收用户ID */
    private Long userId;

    /** 发送人ID（系统消息为空） */
    private Long senderId;

    /** 发送人名称 */
    private String senderName;

    /** 0 系统通知 1 优惠券 2 活动 */
    private Integer type;

    private String title;

    private String content;

    /** 0 未读 1 已读 */
    private Integer isRead;

    private LocalDateTime createdAt;
}