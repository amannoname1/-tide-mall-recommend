package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.User;
import com.tide.user.entity.ChatMessage;
import com.tide.user.entity.Friend;
import com.tide.user.mapper.ChatMessageMapper;
import com.tide.user.mapper.FriendMapper;
import com.tide.user.mapper.UserSearchMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 私聊服务。
 *
 * <h3>相对初版的改动</h3>
 * <ul>
 *   <li><b>发送前校验好友关系</b>：只有互为好友才能私聊，
 *       避免任意 userId 互相发送垃圾消息；</li>
 *   <li><b>好友列表补充真实资料</b>：返回昵称/头像/最后一条消息/未读数，
 *       前端据此渲染会话列表，不再是空荡荡的两行文字；</li>
 *   <li><b>会话列表合并计算</b>：一次查询取回所有相关消息后在内存分组，
 *       避免初版"每个好友都查一次全部会话"的 N+1 查询。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final FriendMapper friendMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final UserSearchMapper userMapper;

    /**
     * 好友列表（含每个好友的最后一条消息与未读数）
     */
    public List<Map<String, Object>> listFriends(Long userId) {
        List<Friend> friends = friendMapper.selectList(
                new LambdaQueryWrapper<Friend>()
                        .eq(Friend::getUserId, userId)
                        .eq(Friend::getStatus, 1));
        if (friends.isEmpty()) {
            return List.of();
        }

        Set<Long> friendIds = friends.stream().map(Friend::getFriendId).collect(Collectors.toSet());

        // 一次取出与所有好友相关的消息，避免 N+1
        List<ChatMessage> all = chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .and(w -> w.eq(ChatMessage::getSenderId, userId).in(ChatMessage::getReceiverId, friendIds))
                        .or(w -> w.eq(ChatMessage::getReceiverId, userId).in(ChatMessage::getSenderId, friendIds))
                        .orderByDesc(ChatMessage::getCreatedAt));

        // 每个好友的最后一条消息
        Map<Long, ChatMessage> lastMsg = new LinkedHashMap<>();
        // 每个好友发给我且未读的数量
        Map<Long, Long> unread = new HashMap<>();
        for (ChatMessage m : all) {
            Long other = Objects.equals(m.getSenderId(), userId) ? m.getReceiverId() : m.getSenderId();
            lastMsg.putIfAbsent(other, m);
            if (Objects.equals(m.getReceiverId(), userId)
                    && Objects.equals(m.getIsRead(), 0)) {
                unread.merge(other, 1L, Long::sum);
            }
        }

        // 好友资料
        Map<Long, User> userMap = userMapper.selectBatchIds(friendIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return friends.stream().map(f -> {
            Map<String, Object> m = new LinkedHashMap<>();
            User u = userMap.get(f.getFriendId());
            m.put("friendId", f.getFriendId());
            // 名称优先取用户表真实数据，t_friend.friend_name 仅作兜底。
            // 这样即便历史数据的 friend_name 有误，前端展示依然正确。
            m.put("friendName", u != null && StringUtils.hasText(u.getNickname())
                    ? u.getNickname()
                    : (u != null && StringUtils.hasText(u.getUsername()) ? u.getUsername() : f.getFriendName()));
            m.put("username", u != null ? u.getUsername() : "");
            m.put("avatar", u != null ? u.getAvatar() : null);
            m.put("role", u != null ? u.getRole() : 0);

            ChatMessage last = lastMsg.get(f.getFriendId());
            m.put("lastMessage", last != null ? last.getContent() : "");
            m.put("lastTime", last != null ? last.getCreatedAt() : null);
            m.put("unread", unread.getOrDefault(f.getFriendId(), 0L));
            return m;
        })
        // 有消息的按时间倒序排前面，没消息的排后面
        .sorted((a, b) -> {
            Object ta = a.get("lastTime"), tb = b.get("lastTime");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return String.valueOf(tb).compareTo(String.valueOf(ta));
        })
        .toList();
    }

    /**
     * 发送私聊消息（需互为好友）
     */
    @Transactional
    public Map<String, Object> sendMessage(Long senderId, Long receiverId, String content) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (!StringUtils.hasText(content)) {
            result.put("success", false);
            result.put("message", "消息内容不能为空");
            return result;
        }
        if (Objects.equals(senderId, receiverId)) {
            result.put("success", false);
            result.put("message", "不能给自己发消息");
            return result;
        }
        if (!isFriend(senderId, receiverId)) {
            result.put("success", false);
            result.put("message", "对方还不是你的好友，请先添加");
            return result;
        }

        ChatMessage msg = new ChatMessage();
        msg.setSenderId(senderId);
        msg.setReceiverId(receiverId);
        msg.setContent(content.trim());
        msg.setIsRead(0);
        chatMessageMapper.insert(msg);

        result.put("success", true);
        result.put("message", "发送成功");
        result.put("data", msg);
        return result;
    }

    /**
     * 获取与某好友的聊天记录（双向，按时间正序），并把收到的消息标记为已读
     */
    @Transactional
    public List<ChatMessage> getConversation(Long userId, Long friendId) {
        List<ChatMessage> all = chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .and(w -> w.eq(ChatMessage::getSenderId, userId).eq(ChatMessage::getReceiverId, friendId))
                        .or(w -> w.eq(ChatMessage::getSenderId, friendId).eq(ChatMessage::getReceiverId, userId))
                        .orderByAsc(ChatMessage::getCreatedAt));

        // 标记收到的为已读
        for (ChatMessage m : all) {
            if (Objects.equals(m.getReceiverId(), userId)
                    && Objects.equals(m.getIsRead(), 0)) {
                m.setIsRead(1);
                chatMessageMapper.updateById(m);
            }
        }
        return all;
    }

    /**
     * 未读私聊总数（导航栏红点）
     */
    public long countUnreadMessages(Long userId) {
        return chatMessageMapper.selectCount(
            new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getReceiverId, userId)
                .eq(ChatMessage::getIsRead, 0)
        );
    }

    /**
     * 是否互为好友
     */
    private boolean isFriend(Long userId, Long friendId) {
        Long c = friendMapper.selectCount(new LambdaQueryWrapper<Friend>()
                .eq(Friend::getUserId, userId)
                .eq(Friend::getFriendId, friendId));
        return c != null && c > 0;
    }
}