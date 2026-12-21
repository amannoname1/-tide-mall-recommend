package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.User;
import com.tide.user.entity.Friend;
import com.tide.user.entity.FriendRequest;
import com.tide.user.mapper.FriendMapper;
import com.tide.user.mapper.FriendRequestMapper;
import com.tide.user.mapper.UserSearchMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 好友关系服务。
 *
 * <h3>核心设计</h3>
 * <ul>
 *   <li><b>好友是双向的</b>：A 加 B 成功后，t_friend 会插入两条记录
 *       （A→B 与 B→A），这样双方的好友列表都能看到对方。
 *       只写单向是初版的问题——被加的一方永远看不到申请人。</li>
 *   <li><b>申请需同意</b>：0待处理 → 1已同意 / 2已拒绝，
 *       避免被陌生人直接加为好友。</li>
 *   <li><b>幂等与去重</b>：已互为好友不再重复申请；
 *       对方已向你发过申请时，再次申请自动视为互相同意。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FriendService {

    private final FriendMapper friendMapper;
    private final FriendRequestMapper requestMapper;
    private final UserSearchMapper userSearchMapper;
    private final MessageService messageService;

    /**
     * 搜索用户（用于添加好友）
     *
     * @param keyword 用户名或昵称关键字
     */
    public List<Map<String, Object>> searchUsers(Long currentUserId, String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        List<User> users = userSearchMapper.searchUsers(currentUserId, keyword.trim(), 10);
        if (users.isEmpty()) {
            return List.of();
        }

        Set<Long> friendIds = friendMapper.selectList(
                        new LambdaQueryWrapper<Friend>().eq(Friend::getUserId, currentUserId))
                .stream().map(Friend::getFriendId).collect(Collectors.toSet());

        // 我发出的待处理申请
        Set<Long> pendingOut = requestMapper.selectList(
                        new LambdaQueryWrapper<FriendRequest>()
                                .eq(FriendRequest::getFromUserId, currentUserId)
                                .eq(FriendRequest::getStatus, FriendRequest.PENDING))
                .stream().map(FriendRequest::getToUserId).collect(Collectors.toSet());

        // 别人发给我的待处理申请（用于提示"对方也申请了你"）
        Set<Long> pendingIn = requestMapper.selectList(
                        new LambdaQueryWrapper<FriendRequest>()
                                .eq(FriendRequest::getToUserId, currentUserId)
                                .eq(FriendRequest::getStatus, FriendRequest.PENDING))
                .stream().map(FriendRequest::getFromUserId).collect(Collectors.toSet());

        return users.stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("nickname", u.getNickname());
            m.put("avatar", u.getAvatar());
            m.put("role", u.getRole());
            // 关系状态，前端据此决定按钮文案
            m.put("isFriend", friendIds.contains(u.getId()));
            m.put("requested", pendingOut.contains(u.getId()));
            m.put("requestedMe", pendingIn.contains(u.getId()));
            return m;
        }).toList();
    }

    /**
     * 发送好友申请
     *
     * @return 结果说明
     */
    @Transactional
    public Map<String, Object> sendRequest(Long fromUserId, Long toUserId, String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (Objects.equals(fromUserId, toUserId)) {
            result.put("success", false);
            result.put("message", "不能添加自己为好友");
            return result;
        }

        User target = userSearchMapper.selectById(toUserId);
        if (target == null) {
            result.put("success", false);
            result.put("message", "该用户不存在");
            return result;
        }

        if (isFriend(fromUserId, toUserId)) {
            result.put("success", false);
            result.put("message", "你们已经是好友了");
            return result;
        }

        // 对方已经向我发过申请 → 直接视为互相同意，省一步操作
        FriendRequest reverse = requestMapper.selectOne(
                new LambdaQueryWrapper<FriendRequest>()
                        .eq(FriendRequest::getFromUserId, toUserId)
                        .eq(FriendRequest::getToUserId, fromUserId)
                        .eq(FriendRequest::getStatus, FriendRequest.PENDING));
        if (reverse != null) {
            acceptRequest(fromUserId, reverse.getId());
            result.put("success", true);
            result.put("message", "对方已向你发起过申请，已直接成为好友");
            result.put("autoAccepted", true);
            return result;
        }

        // 已申请过（待处理）→ 幂等返回
        FriendRequest existing = requestMapper.selectOne(
                new LambdaQueryWrapper<FriendRequest>()
                        .eq(FriendRequest::getFromUserId, fromUserId)
                        .eq(FriendRequest::getToUserId, toUserId));
        if (existing != null && Objects.equals(existing.getStatus(), FriendRequest.PENDING)) {
            result.put("success", false);
            result.put("message", "已发送过申请，请等待对方处理");
            return result;
        }

        if (existing != null) {
            // 之前被拒绝过：复用记录重新发起
            existing.setStatus(FriendRequest.PENDING);
            existing.setMessage(message);
            existing.setHandledAt(null);
            existing.setCreatedAt(LocalDateTime.now());
            requestMapper.updateById(existing);
        } else {
            FriendRequest req = new FriendRequest();
            req.setFromUserId(fromUserId);
            req.setToUserId(toUserId);
            req.setMessage(message);
            req.setStatus(FriendRequest.PENDING);
            requestMapper.insert(req);
        }

        // 给对方推一条系统通知，让ta知道有人加好友（不打扰但可感知）
        User from = userSearchMapper.selectById(fromUserId);
        String fromName = displayName(from, fromUserId);
        messageService.pushSystem(toUserId, "好友申请",
                fromName + " 请求添加你为好友" + (StringUtils.hasText(message) ? "：" + message : ""));

        result.put("success", true);
        result.put("message", "好友申请已发送");
        return result;
    }

    /**
     * 查看收到的好友申请（含申请人信息）
     */
    public List<Map<String, Object>> listIncoming(Long userId) {
        List<FriendRequest> reqs = requestMapper.selectList(
                new LambdaQueryWrapper<FriendRequest>()
                        .eq(FriendRequest::getToUserId, userId)
                        .eq(FriendRequest::getStatus, FriendRequest.PENDING)
                        .orderByDesc(FriendRequest::getCreatedAt));
        if (reqs.isEmpty()) {
            return List.of();
        }
        Set<Long> fromIds = reqs.stream().map(FriendRequest::getFromUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = userSearchMapper.selectBatchIds(fromIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return reqs.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("fromUserId", r.getFromUserId());
            User u = userMap.get(r.getFromUserId());
            m.put("fromUsername", u != null ? u.getUsername() : "");
            m.put("fromNickname", u != null ? u.getNickname() : "");
            m.put("message", r.getMessage());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
    }

    /**
     * 我发出的申请（用于展示"等待对方同意"）
     */
    public List<Map<String, Object>> listOutgoing(Long userId) {
        List<FriendRequest> reqs = requestMapper.selectList(
                new LambdaQueryWrapper<FriendRequest>()
                        .eq(FriendRequest::getFromUserId, userId)
                        .eq(FriendRequest::getStatus, FriendRequest.PENDING)
                        .orderByDesc(FriendRequest::getCreatedAt));
        if (reqs.isEmpty()) {
            return List.of();
        }
        Set<Long> toIds = reqs.stream().map(FriendRequest::getToUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = userSearchMapper.selectBatchIds(toIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return reqs.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("toUserId", r.getToUserId());
            User u = userMap.get(r.getToUserId());
            m.put("toUsername", u != null ? u.getUsername() : "");
            m.put("toNickname", u != null ? u.getNickname() : "");
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
    }

    /**
     * 同意好友申请：双向建立好友关系
     */
    @Transactional
    public Map<String, Object> acceptRequest(Long currentUserId, Long requestId) {
        Map<String, Object> result = new LinkedHashMap<>();
        FriendRequest req = requestMapper.selectById(requestId);
        if (req == null) {
            result.put("success", false);
            result.put("message", "申请不存在");
            return result;
        }
        if (!Objects.equals(req.getToUserId(), currentUserId)) {
            result.put("success", false);
            result.put("message", "无权处理该申请");
            return result;
        }
        if (!Objects.equals(req.getStatus(), FriendRequest.PENDING)) {
            result.put("success", false);
            result.put("message", "该申请已处理");
            return result;
        }

        req.setStatus(FriendRequest.ACCEPTED);
        req.setHandledAt(LocalDateTime.now());
        requestMapper.updateById(req);

        // 关键：双向写入，双方都能看到对方。
        // 注意参数顺序：fromName 是"申请人自己的名字"，toName 是"被申请人自己的名字"，
        // addFriendPair 内部会正确地把"对方的名字"写进各自的记录。
        User fromUser = userSearchMapper.selectById(req.getFromUserId());
        User toUser = userSearchMapper.selectById(currentUserId);
        addFriendPair(req.getFromUserId(), displayName(fromUser, req.getFromUserId()),
                currentUserId, displayName(toUser, currentUserId));

        // 通知申请人
        messageService.pushSystem(req.getFromUserId(), "好友申请已通过",
                displayName(toUser, currentUserId) + " 已同意你的好友申请，现在可以开始聊天了");

        result.put("success", true);
        result.put("message", "已添加为好友");
        return result;
    }

    /**
     * 拒绝好友申请
     */
    @Transactional
    public Map<String, Object> rejectRequest(Long currentUserId, Long requestId) {
        Map<String, Object> result = new LinkedHashMap<>();
        FriendRequest req = requestMapper.selectById(requestId);
        if (req == null || !Objects.equals(req.getToUserId(), currentUserId)) {
            result.put("success", false);
            result.put("message", "申请不存在或无权处理");
            return result;
        }
        if (!Objects.equals(req.getStatus(), FriendRequest.PENDING)) {
            result.put("success", false);
            result.put("message", "该申请已处理");
            return result;
        }
        req.setStatus(FriendRequest.REJECTED);
        req.setHandledAt(LocalDateTime.now());
        requestMapper.updateById(req);

        result.put("success", true);
        result.put("message", "已拒绝该申请");
        return result;
    }

    /**
     * 删除好友：双向删除
     */
    @Transactional
    public Map<String, Object> removeFriend(Long userId, Long friendId) {
        Map<String, Object> result = new LinkedHashMap<>();
        friendMapper.delete(new LambdaQueryWrapper<Friend>()
                .eq(Friend::getUserId, userId).eq(Friend::getFriendId, friendId));
        friendMapper.delete(new LambdaQueryWrapper<Friend>()
                .eq(Friend::getUserId, friendId).eq(Friend::getFriendId, userId));
        // 同时清理申请记录，便于日后重新添加
        requestMapper.delete(new LambdaQueryWrapper<FriendRequest>()
                .and(w -> w.eq(FriendRequest::getFromUserId, userId).eq(FriendRequest::getToUserId, friendId))
                .or(w -> w.eq(FriendRequest::getFromUserId, friendId).eq(FriendRequest::getToUserId, userId)));
        result.put("success", true);
        result.put("message", "已删除好友");
        return result;
    }

    /**
     * 是否已是好友
     */
    public boolean isFriend(Long userId, Long otherId) {
        Long c = friendMapper.selectCount(new LambdaQueryWrapper<Friend>()
                .eq(Friend::getUserId, userId)
                .eq(Friend::getFriendId, otherId));
        return c != null && c > 0;
    }

    // ==================== 内部方法 ====================

    /**
     * 写入双向好友关系。
     *
     * <p><b>参数语义必须精确</b>（这里踩过坑）：
     * t_friend 中每条记录的 friend_name 存的是"<b>好友的名字</b>"，不是自己的名字。
     * 两个参数刻意拆成 fromName / toName 两个独立名字字段，
     * 避免出现"把 A 的名字写进了 A→B 这条记录"的自引用错误。
     *
     * @param fromUserId 申请人ID
     * @param fromName   申请人的昵称（应写入 to→from 这条记录）
     * @param toUserId   被申请人ID
     * @param toName     被申请人的昵称（应写入 from→to 这条记录）
     */
    private void addFriendPair(Long fromUserId, String fromName, Long toUserId, String toName) {
        // from 的好友是 to，所以 from 这条记录要存 to 的名字
        insertIfAbsent(fromUserId, toUserId, toName);
        // to 的好友是 from，所以 to 这条记录要存 from 的名字
        insertIfAbsent(toUserId, fromUserId, fromName);
    }

    private void insertIfAbsent(Long userId, Long friendId, String friendName) {
        Long exists = friendMapper.selectCount(new LambdaQueryWrapper<Friend>()
                .eq(Friend::getUserId, userId)
                .eq(Friend::getFriendId, friendId));
        if (exists != null && exists > 0) {
            return;
        }
        Friend f = new Friend();
        f.setUserId(userId);
        f.setFriendId(friendId);
        f.setFriendName(friendName);
        f.setStatus(1);
        friendMapper.insert(f);
    }

    /**
     * 展示名：优先昵称，其次用户名，兜底 "用户{id}"
     */
    private String displayName(User u, Long fallbackId) {
        if (u == null) {
            return "用户" + fallbackId;
        }
        if (StringUtils.hasText(u.getNickname())) {
            return u.getNickname();
        }
        if (StringUtils.hasText(u.getUsername())) {
            return u.getUsername();
        }
        return "用户" + fallbackId;
    }
}