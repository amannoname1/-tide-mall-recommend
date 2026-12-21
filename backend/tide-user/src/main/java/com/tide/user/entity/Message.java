package com.tide.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 站内消息（消息中心）。
 *
 * <p>分类 type：
 * <ul>
 *   <li>0 系统通知（下单、注册等系统事件）</li>
 *   <li>1 优惠券</li>
 *   <li>2 活动（管理员在后台手动推送）</li>
 * </ul>
 *
 * <p>senderId / senderName 用于记录"谁发的"：
 * 管理员在后台推送时写入管理员信息，系统自动生成的消息则为空。
 */
@Data
@TableName("t_message")
public class Message {

    /** 系统通知 */
    public static final int TYPE_SYSTEM = 0;
    /** 优惠券 */
    public static final int TYPE_COUPON = 1;
    /** 活动 */
    public static final int TYPE_ACTIVITY = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收用户ID */
    private Long userId;

    /** 发送人ID（管理员推送时记录，系统消息为空） */
    private Long senderId;

    /** 发送人名称 */
    private String senderName;

    /** 0系统通知 1优惠券 2活动 */
    private Integer type;

    private String title;

    private String content;

    /** 0未读 1已读 */
    private Integer isRead;

    private LocalDateTime createdAt;
}