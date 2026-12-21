package com.tide.user.controller;

import com.tide.common.result.Result;
import com.tide.user.service.FriendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 好友关系接口：搜索用户、申请、同意/拒绝、删除。
 */
@RestController
@RequestMapping("/api/friend")
@RequiredArgsConstructor
public class FriendController {

    private final FriendService friendService;

    /**
     * 搜索用户（用于添加好友）
     */
    @GetMapping("/search")
    public Result<List<Map<String, Object>>> search(@RequestParam Long userId,
                                                    @RequestParam String keyword) {
        return Result.success(friendService.searchUsers(userId, keyword));
    }

    /**
     * 发送好友申请
     */
    @PostMapping("/request")
    public Result<Map<String, Object>> sendRequest(@RequestBody Map<String, Object> body) {
        Long fromUserId = Long.valueOf(body.get("fromUserId").toString());
        Long toUserId = Long.valueOf(body.get("toUserId").toString());
        Object msg = body.get("message");
        return Result.success(friendService.sendRequest(fromUserId, toUserId,
                msg == null ? null : msg.toString()));
    }

    /**
     * 我收到的待处理好友申请
     */
    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> requests(@RequestParam Long userId) {
        return Result.success(friendService.listIncoming(userId));
    }

    /**
     * 我发出的待处理申请
     */
    @GetMapping("/requests/outgoing")
    public Result<List<Map<String, Object>>> outgoing(@RequestParam Long userId) {
        return Result.success(friendService.listOutgoing(userId));
    }

    /**
     * 同意好友申请
     */
    @PostMapping("/accept")
    public Result<Map<String, Object>> accept(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long requestId = Long.valueOf(body.get("requestId").toString());
        return Result.success(friendService.acceptRequest(userId, requestId));
    }

    /**
     * 拒绝好友申请
     */
    @PostMapping("/reject")
    public Result<Map<String, Object>> reject(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long requestId = Long.valueOf(body.get("requestId").toString());
        return Result.success(friendService.rejectRequest(userId, requestId));
    }

    /**
     * 删除好友
     */
    @DeleteMapping("/remove")
    public Result<Map<String, Object>> remove(@RequestParam Long userId,
                                              @RequestParam Long friendId) {
        return Result.success(friendService.removeFriend(userId, friendId));
    }
}