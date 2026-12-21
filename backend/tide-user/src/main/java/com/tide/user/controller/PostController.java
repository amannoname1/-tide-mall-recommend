package com.tide.user.controller;

import com.tide.common.result.Result;
import com.tide.user.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 晒物社区接口。
 */
@RestController
@RequestMapping("/api/post")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @GetMapping("/feed/product/{productId}")
    public Result<List<Map<String, Object>>> byProduct(@PathVariable Long productId) {
        return Result.success(postService.byProduct(productId));
    }

    /**
     * 动态流
     *
     * @param type hot=最热 / new=最新
     */
    @GetMapping("/feed")
    public Result<Map<String, Object>> feed(@RequestParam(defaultValue = "new") String type,
                                            @RequestParam(required = false) String styleTag,
                                            @RequestParam(required = false) Long userId,
                                            @RequestParam(defaultValue = "1") Integer page,
                                            @RequestParam(defaultValue = "12") Integer size) {
        return Result.success(postService.feed(type, styleTag, userId, page, size));
    }

    /**
     * 发布动态（图片或视频，可挂多件商品）
     */
    @PostMapping("/create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        String title = body.get("title") == null ? null : body.get("title").toString();
        String content = body.get("content") == null ? null : body.get("content").toString();
        String images = body.get("images") == null ? null : body.get("images").toString();
        String styleTag = body.get("styleTag") == null ? null : body.get("styleTag").toString();
        String mediaType = body.get("mediaType") == null ? null : body.get("mediaType").toString();
        String videoUrl = body.get("videoUrl") == null ? null : body.get("videoUrl").toString();
        String videoCover = body.get("videoCover") == null ? null : body.get("videoCover").toString();
        Double aspectRatio = body.get("aspectRatio") == null
                ? null : Double.valueOf(body.get("aspectRatio").toString());

        // 关联商品：兼容 productIds（数组）与 productId（单个）
        String postCate = body.get("postCate") == null ? null : body.get("postCate").toString();

        Object productIds = body.get("productIds");
        if (productIds == null) {
            productIds = body.get("productId");
        }

        return Result.success(postService.create(userId, productIds, title, content,
                images, styleTag, mediaType, videoUrl, videoCover, aspectRatio, postCate));
    }

    /**
     * 动态详情
     */
    @GetMapping("/detail/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id,
                                              @RequestParam(required = false) Long userId) {
        return Result.success(postService.detail(id, userId));
    }

    /**
     * 我的动态
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam Long userId) {
        return Result.success(postService.myPosts(userId));
    }

    /**
     * 点赞 / 取消点赞
     */
    @PostMapping("/like/{id}")
    public Result<Map<String, Object>> like(@PathVariable Long id,
                                            @RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        return Result.success(postService.toggleLike(id, userId));
    }

    /**
     * 评论
     */
    @PostMapping("/comment/{id}")
    public Result<Map<String, Object>> comment(@PathVariable Long id,
                                               @RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        String content = body.get("content") == null ? null : body.get("content").toString();
        return Result.success(postService.comment(id, userId, content));
    }

    /**
     * 删除自己的动态
     */
    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> delete(@PathVariable Long id, @RequestParam Long userId) {
        return Result.success(postService.delete(id, userId));
    }
}
