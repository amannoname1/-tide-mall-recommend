package com.tide.user.controller;

import com.tide.common.result.Result;
import com.tide.user.entity.Message;
import com.tide.user.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
public class MessageController {
    private final MessageService messageService;

    /**
     * 消息列表，可按分类过滤
     *
     * @param type 0系统通知 1优惠券 2活动；不传返回全部
     */
    @GetMapping("/list")
    public Result<List<Message>> list(@RequestParam Long userId,
                                      @RequestParam(required = false) Integer type) {
        return Result.success(messageService.listByUser(userId, type));
    }

    @GetMapping("/unread")
    public Result<Long> unread(@RequestParam Long userId) {
        return Result.success(messageService.countUnread(userId));
    }

    @PostMapping("/read/{id}")
    public Result<Void> markRead(@PathVariable Long id) {
        messageService.markRead(id);
        return Result.success();
    }

    @PostMapping("/read-all")
    public Result<Void> markAllRead(@RequestParam Long userId) {
        messageService.markAllRead(userId);
        return Result.success();
    }

    /**
     * 管理员推送消息给指定用户（消息中心后台）
     */
    @PostMapping("/admin/push")
    public Result<Map<String, Object>> adminPush(@RequestBody Map<String, Object> body) {
        Long operatorId = Long.valueOf(body.get("operatorId").toString());
        Long userId = Long.valueOf(body.get("userId").toString());
        Integer type = body.get("type") == null ? null : Integer.valueOf(body.get("type").toString());
        String title = body.get("title") == null ? null : body.get("title").toString();
        String content = body.get("content") == null ? null : body.get("content").toString();
        return Result.success(messageService.adminPush(operatorId, userId, type, title, content));
    }

    /**
     * 管理员群发消息给所有用户（运营公告）
     */
    @PostMapping("/admin/broadcast")
    public Result<Map<String, Object>> broadcast(@RequestBody Map<String, Object> body) {
        Long operatorId = Long.valueOf(body.get("operatorId").toString());
        Integer type = body.get("type") == null ? null : Integer.valueOf(body.get("type").toString());
        String title = body.get("title") == null ? null : body.get("title").toString();
        String content = body.get("content") == null ? null : body.get("content").toString();
        boolean includeAdmin = Boolean.parseBoolean(
                String.valueOf(body.getOrDefault("includeAdmin", false)));
        return Result.success(messageService.broadcast(operatorId, type, title, content, includeAdmin));
    }

    /**
     * 管理员查看自己发出的推送记录
     */
    @GetMapping("/admin/sent")
    public Result<List<Message>> sent(@RequestParam Long operatorId) {
        return Result.success(messageService.listSentBy(operatorId));
    }

    /** 兼容旧接口：管理员推送优惠券 */
    @PostMapping("/push")
    public Result<Void> pushCoupon(@RequestParam Long userId,
                                    @RequestParam String title,
                                    @RequestParam String content) {
        messageService.pushCoupon(userId, title, content);
        return Result.success();
    }
}