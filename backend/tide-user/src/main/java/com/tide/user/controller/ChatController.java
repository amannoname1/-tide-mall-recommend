package com.tide.user.controller;

import com.tide.common.result.Result;
import com.tide.user.entity.ChatMessage;
import com.tide.user.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;

    /**
     * 好友列表（含最后一条消息与未读数）
     */
    @GetMapping("/friends")
    public Result<List<Map<String, Object>>> friends(@RequestParam Long userId) {
        return Result.success(chatService.listFriends(userId));
    }

    /**
     * 发送私聊消息（需互为好友）
     */
    @PostMapping("/send")
    public Result<Map<String, Object>> send(@RequestBody Map<String, Object> body) {
        Long senderId = Long.valueOf(body.get("senderId").toString());
        Long receiverId = Long.valueOf(body.get("receiverId").toString());
        String content = body.get("content").toString();
        return Result.success(chatService.sendMessage(senderId, receiverId, content));
    }

    @GetMapping("/conversation")
    public Result<List<ChatMessage>> conversation(@RequestParam Long userId,
                                                   @RequestParam Long friendId) {
        return Result.success(chatService.getConversation(userId, friendId));
    }

    @GetMapping("/unread")
    public Result<Long> unread(@RequestParam Long userId) {
        return Result.success(chatService.countUnreadMessages(userId));
    }
}