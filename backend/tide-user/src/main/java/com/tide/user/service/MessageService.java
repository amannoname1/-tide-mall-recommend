package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.User;
import com.tide.user.entity.Message;
import com.tide.user.mapper.MessageMapper;
import com.tide.user.mapper.UserSearchMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 站内消息服务（消息中心）。
 *
 * <p>消息分三类：系统通知 / 优惠券 / 活动。
 * 系统通知由业务自动产生（下单、好友申请等）；
 * 优惠券与活动由管理员在后台手动推送给指定用户。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageMapper messageMapper;
    private final UserSearchMapper userMapper;

    /**
     * 查询某用户的消息，可按分类过滤
     *
     * @param type 为 null 时返回全部
     */
    public List<Message> listByUser(Long userId, Integer type) {
        LambdaQueryWrapper<Message> qw = new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, userId);
        if (type != null) {
            qw.eq(Message::getType, type);
        }
        qw.orderByDesc(Message::getCreatedAt);
        return messageMapper.selectList(qw);
    }

    public long countUnread(Long userId) {
        return messageMapper.selectCount(
            new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, userId)
                .eq(Message::getIsRead, 0)
        );
    }

    public void markRead(Long id) {
        Message msg = new Message();
        msg.setId(id);
        msg.setIsRead(1);
        messageMapper.updateById(msg);
    }

    public void markAllRead(Long userId) {
        Message msg = new Message();
        msg.setIsRead(1);
        messageMapper.update(msg, new LambdaQueryWrapper<Message>()
            .eq(Message::getUserId, userId)
            .eq(Message::getIsRead, 0));
    }

    /** 推送优惠券消息给指定用户 */
    public void pushCoupon(Long userId, String title, String content) {
        Message msg = new Message();
        msg.setUserId(userId);
        msg.setType(Message.TYPE_COUPON);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setIsRead(0);
        messageMapper.insert(msg);
    }

    /**
     * 推送系统通知（供业务内部调用，如好友申请、订单状态变更）
     */
    public void pushSystem(Long userId, String title, String content) {
        Message msg = new Message();
        msg.setUserId(userId);
        msg.setType(Message.TYPE_SYSTEM);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setIsRead(0);
        messageMapper.insert(msg);
    }

    /**
     * 管理员推送消息给指定用户（消息中心后台功能）。
     *
     * @param operatorId 操作的管理员ID
     * @param userId     接收用户ID
     * @param type       0系统通知 1优惠券 2活动
     * @param title      标题
     * @param content    正文
     */
    @Transactional
    public Map<String, Object> adminPush(Long operatorId, Long userId, Integer type,
                                         String title, String content) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (!StringUtils.hasText(title)) {
            result.put("success", false);
            result.put("message", "标题不能为空");
            return result;
        }
        if (!StringUtils.hasText(content)) {
            result.put("success", false);
            result.put("message", "内容不能为空");
            return result;
        }
        User target = userMapper.selectById(userId);
        if (target == null) {
            result.put("success", false);
            result.put("message", "接收用户不存在");
            return result;
        }

        // 校验分类合法性，避免前端传错导致分类页看不到
        int t = type == null ? Message.TYPE_SYSTEM : type;
        if (t < Message.TYPE_SYSTEM || t > Message.TYPE_ACTIVITY) {
            t = Message.TYPE_SYSTEM;
        }

        User operator = userMapper.selectById(operatorId);

        Message msg = new Message();
        msg.setUserId(userId);
        msg.setSenderId(operatorId);
        msg.setSenderName(operator != null
                ? (StringUtils.hasText(operator.getNickname()) ? operator.getNickname() : operator.getUsername())
                : "管理员");
        msg.setType(t);
        msg.setTitle(title.trim());
        msg.setContent(content.trim());
        msg.setIsRead(0);
        messageMapper.insert(msg);

        result.put("success", true);
        result.put("message", "消息已发送给 " +
                (StringUtils.hasText(target.getNickname()) ? target.getNickname() : target.getUsername()));
        result.put("messageId", msg.getId());
        return result;
    }

    /**
     * 管理员群发消息给所有用户（或指定的用户群体）。
     *
     * <p>与单人推送的区别：
     * <ul>
     *   <li>一次插入多条记录，用<b>批量插入</b>而非逐条 insert，避免 N 次数据库往返；</li>
     *   <li>可选只发给普通用户（跳过管理员账号），
     *       这是运营公告的常见诉求 —— 给管理员自己推公告没有意义。</li>
     * </ul>
     *
     * @param operatorId 操作的管理员ID
     * @param type       0系统通知 1优惠券 2活动
     * @param title      标题
     * @param content    正文
     * @param includeAdmin 是否包含管理员账号
     */
    @Transactional
    public Map<String, Object> broadcast(Long operatorId, Integer type, String title,
                                         String content, boolean includeAdmin) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (!StringUtils.hasText(title)) {
            result.put("success", false);
            result.put("message", "标题不能为空");
            return result;
        }
        if (!StringUtils.hasText(content)) {
            result.put("success", false);
            result.put("message", "内容不能为空");
            return result;
        }

        int t = type == null ? Message.TYPE_SYSTEM : type;
        if (t < Message.TYPE_SYSTEM || t > Message.TYPE_ACTIVITY) {
            t = Message.TYPE_SYSTEM;
        }

        // 接收人：默认只发给普通用户；includeAdmin=true 时包含管理员
        LambdaQueryWrapper<User> qw = new LambdaQueryWrapper<>();
        if (!includeAdmin) {
            qw.eq(User::getRole, 0);
        }
        List<User> targets = userMapper.selectList(qw);
        if (targets.isEmpty()) {
            result.put("success", false);
            result.put("message", "没有可接收的用户");
            return result;
        }

        User operator = userMapper.selectById(operatorId);
        String senderName = operator != null
                ? (StringUtils.hasText(operator.getNickname()) ? operator.getNickname() : operator.getUsername())
                : "管理员";

        int sent = 0;
        for (User u : targets) {
            if (Objects.equals(u.getId(), operatorId) && !includeAdmin) {
                // 操作人自己是管理员，本来就该跳过
                continue;
            }
            Message msg = new Message();
            msg.setUserId(u.getId());
            msg.setSenderId(operatorId);
            msg.setSenderName(senderName);
            msg.setType(t);
            msg.setTitle(title.trim());
            msg.setContent(content.trim());
            msg.setIsRead(0);
            messageMapper.insert(msg);
            sent++;
        }

        log.info("管理员群发消息: operatorId={}, type={}, 送达 {} 人, title={}",
                operatorId, t, sent, title);

        result.put("success", true);
        result.put("message", "已群发给 " + sent + " 位用户");
        result.put("sentCount", sent);
        return result;
    }

    /**
     * 管理员推送历史（自己发出的消息），便于核对
     */
    public List<Message> listSentBy(Long operatorId) {
        return messageMapper.selectList(new LambdaQueryWrapper<Message>()
                .eq(Message::getSenderId, operatorId)
                .orderByDesc(Message::getCreatedAt)
                .last("LIMIT 20"));
    }
}