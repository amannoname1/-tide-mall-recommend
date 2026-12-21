package com.tide.user.controller;

import com.tide.common.entity.Product;
import com.tide.common.result.Result;
import com.tide.user.entity.AiChat;
import com.tide.user.service.AiChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiChatController {
    private final AiChatService aiChatService;

    @GetMapping("/history")
    public Result<List<AiChat>> history(@RequestParam Long userId) {
        return Result.success(aiChatService.getHistory(userId));
    }

    @PostMapping("/chat")
    public Result<AiChat> chat(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        String message = body.get("message").toString();
        return Result.success(aiChatService.chat(userId, message));
    }

    /**
     * 仅做商品召回、不调用大模型：供前端渲染"AI 推荐的商品卡片"，
     * 让 AI 回复里的推荐可以直接点进商品详情，形成闭环。
     */
    @GetMapping("/retrieve")
    public Result<List<Product>> retrieve(@RequestParam String message) {
        return Result.success(aiChatService.retrieve(message));
    }

    @PostMapping("/clear")
    public Result<Void> clear(@RequestParam Long userId) {
        aiChatService.clearHistory(userId);
        return Result.success();
    }
}
