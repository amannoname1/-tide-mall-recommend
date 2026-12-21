package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Post;
import com.tide.common.entity.PostComment;
import com.tide.common.entity.PostLike;
import com.tide.common.entity.Product;
import com.tide.common.entity.User;
import com.tide.common.entity.UserBehavior;
import com.tide.common.exception.BizException;
import com.tide.user.mapper.PostCommentMapper;
import com.tide.user.mapper.PostLikeMapper;
import com.tide.user.mapper.PostMapper;
import com.tide.user.mapper.UserBehaviorMapper;
import com.tide.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 晒物社区服务。
 *
 * <h3>为什么要和推荐系统打通</h3>
 * 得物最早就是球鞋社区起家的——内容才是推荐算法的燃料。
 * 如果社区只是"发帖+点赞"的孤岛，对推荐毫无贡献。
 *
 * <p>这里的做法：把社区行为<b>写入 t_user_behavior</b>。
 * 用户浏览/点赞带商品的动态时，记一条与商品相关的行为，
 * ItemCF 的输入维度立刻从"浏览+收藏+购买"扩展到"内容互动"，
 * 这是内容电商区别于传统电商的核心链路。
 *
 * <h3>点赞的一致性</h3>
 * 点赞用唯一索引 (post_id, user_id) 防重复，
 * 取消点赞是<b>删除记录</b>而不是"计数减一"，
 * 避免并发下计数被减成负数。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostService {

    private final PostMapper postMapper;
    private final PostLikeMapper likeMapper;
    private final PostCommentMapper commentMapper;
    private final UserMapper userMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final com.tide.user.mapper.ProductMapper productMapper;
    private final com.tide.user.mapper.PostProductMapper postProductMapper;

    // ==================== 发布 ====================

    /**
     * 发布动态（支持图片或视频，可挂多件商品）。
     *
     * @param productIds 关联商品 id 列表，JSON 数组或逗号分隔字符串都可
     * @param mediaType  image / video
     * @param videoUrl   视频地址（mediaType=video 时必填）
     * @param videoCover 视频封面
     */
    @Transactional
    public Map<String, Object> create(Long userId, Object productIds, String title,
                                      String content, String images, String styleTag,
                                      String mediaType, String videoUrl, String videoCover,
                                      Double aspectRatio, String postCate) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (!StringUtils.hasText(content)) {
            throw new BizException(400, "内容不能为空");
        }
        if (content.length() > 2000) {
            throw new BizException(400, "内容过长（最多 2000 字）");
        }

        String type = StringUtils.hasText(mediaType) ? mediaType.trim() : "image";
        if (!"image".equals(type) && !"video".equals(type)) {
            throw new BizException(400, "媒体类型只能是 image 或 video");
        }
        if ("video".equals(type) && !StringUtils.hasText(videoUrl)) {
            throw new BizException(400, "请上传视频或填写视频地址");
        }
        if ("image".equals(type) && !StringUtils.hasText(images)) {
            throw new BizException(400, "请至少上传一张图片");
        }

        Post p = new Post();
        p.setUserId(userId);
        p.setTitle(trim(title, 100));
        p.setContent(content.trim());
        p.setImages(trim(images, 1000));
        p.setStyleTag(trim(styleTag, 20));
        // 社区内容分类：ootd/guide/haul/review/mix，非法值回退 ootd
        p.setPostCate(normalizeCate(postCate));
        p.setMediaType(type);
        p.setVideoUrl(trim(videoUrl, 500));
        p.setVideoCover(trim(videoCover, 500));
        // 宽高比用于瀑布流占位，默认 1:1
        p.setAspectRatio(java.math.BigDecimal.valueOf(
                aspectRatio == null || aspectRatio <= 0 ? 1.0 : aspectRatio));
        p.setLikeCount(0);
        p.setCommentCount(0);
        p.setViewCount(0);
        p.setStatus(1);
        postMapper.insert(p);

        // 关联商品：写关联表，同时把第一件写回 post.product_id 兼容旧逻辑
        List<Long> pids = parseIds(productIds);
        if (!pids.isEmpty()) {
            p.setProductId(pids.get(0));
            postMapper.updateById(p);

            int i = 0;
            for (Long pid : pids) {
                com.tide.common.entity.PostProduct pp = new com.tide.common.entity.PostProduct();
                pp.setPostId(p.getId());
                pp.setProductId(pid);
                pp.setSortOrder(i++);
                try {
                    postProductMapper.insert(pp);
                } catch (Exception e) {
                    // 重复关联忽略即可
                }
            }
        }

        // 发帖行为记为一次商品互动（取第一件）
        if (p.getProductId() != null) {
            recordBehavior(userId, p.getProductId(), "post");
        }

        out.put("success", true);
        out.put("message", "发布成功");
        out.put("postId", p.getId());
        return out;
    }

    /**
     * 解析前端传来的商品 id 集合。
     * 兼容 List、JSON 数组字符串、"1,2,3" 三种形式。
     */
    private List<Long> parseIds(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw == null) {
            return out;
        }
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                try {
                    out.add(Long.valueOf(o.toString().trim()));
                } catch (Exception ignore) { }
            }
            return out;
        }
        String s = raw.toString().trim().replace("[", "").replace("]", "").replace("\"", "");
        if (s.isEmpty()) {
            return out;
        }
        for (String part : s.split(",")) {
            try {
                out.add(Long.valueOf(part.trim()));
            } catch (Exception ignore) { }
        }
        return out;
    }

    // ==================== 列表 ====================

    /**
     * 动态流
     *
     * @param type hot=最热 / new=最新 / following=只看关注（此处未实现关注，等同最新）
     * @param styleTag 按风格筛选
     * @param userId 当前用户（用于标记"我是否点过赞"）
     */
    public Map<String, Object> feed(String type, String styleTag, Long userId, int page, int size) {
        LambdaQueryWrapper<Post> qw = new LambdaQueryWrapper<Post>().eq(Post::getStatus, 1);
        if (StringUtils.hasText(styleTag)) {
            qw.eq(Post::getStyleTag, styleTag);
        }
        if ("hot".equals(type)) {
            // 热度 = 点赞*3 + 评论*5 + 浏览*0.1，用 SQL 表达避免额外字段
            qw.last("ORDER BY (like_count * 3 + comment_count * 5 + view_count * 0.1) DESC, created_at DESC")
              .last("LIMIT " + ((Math.max(page, 1) - 1) * size) + ", " + size);
        } else {
            qw.orderByDesc(Post::getCreatedAt)
              .last("LIMIT " + ((Math.max(page, 1) - 1) * size) + ", " + size);
        }

        List<Post> rows = postMapper.selectList(qw);
        Long total = postMapper.selectCount(new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, 1)
                .eq(StringUtils.hasText(styleTag), Post::getStyleTag, styleTag));

        // 批量取"我点过赞的帖子"，避免 N+1
        Set<Long> liked = new HashSet<>();
        if (userId != null && !rows.isEmpty()) {
            List<Long> ids = new ArrayList<>();
            for (Post p : rows) {
                ids.add(p.getId());
            }
            List<PostLike> likes = likeMapper.selectList(new LambdaQueryWrapper<PostLike>()
                    .eq(PostLike::getUserId, userId)
                    .in(PostLike::getPostId, ids));
            for (PostLike l : likes) {
                liked.add(l.getPostId());
            }
        }

        List<Map<String, Object>> list = new ArrayList<>();
        for (Post p : rows) {
            list.add(toVO(p, liked.contains(p.getId())));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", total);
        return out;
    }

    public List<Map<String, Object>> byProduct(Long productId) {
        return postMapper.selectList(new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, 1)
                .and(query -> query.eq(Post::getProductId, productId)
                        .or().inSql(Post::getId, "SELECT post_id FROM t_post_product WHERE product_id = " + productId))
                .orderByDesc(Post::getLikeCount, Post::getCreatedAt)
                .last("LIMIT 4")).stream().map(post -> toVO(post, null)).toList();
    }

    /**
     * 动态详情（浏览数 +1）
     */
    @Transactional
    public Map<String, Object> detail(Long postId, Long userId) {
        Post p = postMapper.selectById(postId);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(404, "动态不存在");
        }
        postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .setSql("view_count = view_count + 1"));

        boolean liked = userId != null && likeMapper.selectCount(
                new LambdaQueryWrapper<PostLike>()
                        .eq(PostLike::getPostId, postId)
                        .eq(PostLike::getUserId, userId)) > 0;

        Map<String, Object> vo = toVO(p, liked);
        vo.put("comments", comments(postId));
        return vo;
    }

    /**
     * 我的动态
     */
    public List<Map<String, Object>> myPosts(Long userId) {
        List<Post> rows = postMapper.selectList(new LambdaQueryWrapper<Post>()
                .eq(Post::getUserId, userId)
                .eq(Post::getStatus, 1)
                .orderByDesc(Post::getCreatedAt)
                .last("LIMIT 50"));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Post p : rows) {
            list.add(toVO(p, null));
        }
        return list;
    }

    // ==================== 互动 ====================

    /**
     * 点赞 / 取消点赞（切换）
     */
    @Transactional
    public Map<String, Object> toggleLike(Long postId, Long userId) {
        Map<String, Object> out = new LinkedHashMap<>();
        Post p = postMapper.selectById(postId);
        if (p == null || p.getStatus() != 1) {
            throw new BizException(404, "动态不存在");
        }

        Long exists = likeMapper.selectCount(new LambdaQueryWrapper<PostLike>()
                .eq(PostLike::getPostId, postId)
                .eq(PostLike::getUserId, userId));

        boolean liked;
        if (exists != null && exists > 0) {
            // 取消点赞：删记录再重算计数，杜绝负数和重复
            likeMapper.delete(new LambdaQueryWrapper<PostLike>()
                    .eq(PostLike::getPostId, postId)
                    .eq(PostLike::getUserId, userId));
            liked = false;
        } else {
            PostLike l = new PostLike();
            l.setPostId(postId);
            l.setUserId(userId);
            likeMapper.insert(l);
            liked = true;

            // 点赞带商品的动态 -> 记为推荐行为
            if (p.getProductId() != null) {
                recordBehavior(userId, p.getProductId(), "like_post");
            }
        }

        // 以实际记录数回写计数，保证与真实点赞数一致
        Long cnt = likeMapper.selectCount(new LambdaQueryWrapper<PostLike>()
                .eq(PostLike::getPostId, postId));
        postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .set(Post::getLikeCount, cnt == null ? 0 : cnt.intValue()));

        out.put("success", true);
        out.put("liked", liked);
        out.put("likeCount", cnt == null ? 0 : cnt);
        return out;
    }

    /**
     * 评论
     */
    @Transactional
    public Map<String, Object> comment(Long postId, Long userId, String content) {
        if (!StringUtils.hasText(content)) {
            throw new BizException(400, "评论内容不能为空");
        }
        Post p = postMapper.selectById(postId);
        if (p == null || p.getStatus() != 1) {
            throw new BizException(404, "动态不存在");
        }

        PostComment c = new PostComment();
        c.setPostId(postId);
        c.setUserId(userId);
        c.setContent(content.trim().length() > 500
                ? content.trim().substring(0, 500) : content.trim());
        commentMapper.insert(c);

        // 计数以真实条数为准
        Long cnt = commentMapper.selectCount(new LambdaQueryWrapper<PostComment>()
                .eq(PostComment::getPostId, postId));
        postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .set(Post::getCommentCount, cnt == null ? 0 : cnt.intValue()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "评论成功");
        out.put("commentCount", cnt == null ? 0 : cnt);
        return out;
    }

    public List<Map<String, Object>> comments(Long postId) {
        List<PostComment> rows = commentMapper.selectList(new LambdaQueryWrapper<PostComment>()
                .eq(PostComment::getPostId, postId)
                .orderByAsc(PostComment::getCreatedAt)
                .last("LIMIT 100"));
        List<Map<String, Object>> list = new ArrayList<>();
        for (PostComment c : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("content", c.getContent());
            m.put("createdAt", c.getCreatedAt());
            User u = userMapper.selectById(c.getUserId());
            m.put("userName", displayName(u));
            list.add(m);
        }
        return list;
    }

    /**
     * 删除自己的动态
     */
    @Transactional
    public Map<String, Object> delete(Long postId, Long userId) {
        Post p = postMapper.selectById(postId);
        if (p == null || !p.getUserId().equals(userId)) {
            throw new BizException(400, "无权删除该动态");
        }
        postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .set(Post::getStatus, 0));
        return Map.of("success", true, "message", "已删除");
    }

    // ==================== 内部 ====================

    private Map<String, Object> toVO(Post p, Boolean liked) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("userId", p.getUserId());
        m.put("title", p.getTitle());
        m.put("content", p.getContent());
        m.put("images", p.getImages());
        m.put("styleTag", p.getStyleTag());
        // 社区内容分类，前端据此做筛选
        m.put("postCate", p.getPostCate() == null ? "ootd" : p.getPostCate());
        m.put("likeCount", p.getLikeCount());
        m.put("commentCount", p.getCommentCount());
        m.put("viewCount", p.getViewCount());
        m.put("createdAt", p.getCreatedAt());
        // 媒体信息：前端据此决定渲染 <img> 还是 <video>
        m.put("mediaType", p.getMediaType() == null ? "image" : p.getMediaType());
        m.put("videoUrl", p.getVideoUrl());
        m.put("videoCover", p.getVideoCover());
        m.put("aspectRatio", p.getAspectRatio() == null ? 1.0 : p.getAspectRatio());
        if (liked != null) {
            m.put("liked", liked);
        }

        User u = userMapper.selectById(p.getUserId());
        m.put("userName", displayName(u));
        m.put("userAvatar", u != null ? u.getAvatar() : null);

        // ---------- 关联商品（图片/视频下方可点击的商品卡）----------
        List<Map<String, Object>> products = new ArrayList<>();
        List<com.tide.common.entity.PostProduct> links = postProductMapper.selectList(
                new LambdaQueryWrapper<com.tide.common.entity.PostProduct>()
                        .eq(com.tide.common.entity.PostProduct::getPostId, p.getId())
                        .orderByAsc(com.tide.common.entity.PostProduct::getSortOrder));
        for (com.tide.common.entity.PostProduct link : links) {
            Product prod = productMapper.selectById(link.getProductId());
            if (prod == null) {
                continue;
            }
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", prod.getId());
            pm.put("name", prod.getName());
            pm.put("image", prod.getImage());
            pm.put("price", prod.getPrice());
            pm.put("originalPrice", prod.getOriginalPrice());
            pm.put("shopId", prod.getShopId());
            products.add(pm);
        }
        m.put("products", products);

        // 兼容：第一件商品也平铺出来（旧模板在用）
        if (!products.isEmpty()) {
            Map<String, Object> first = products.get(0);
            m.put("productId", first.get("id"));
            m.put("productName", first.get("name"));
            m.put("productImage", first.get("image"));
            m.put("productPrice", first.get("price"));
        }

        return m;
    }

    private String displayName(User u) {
        if (u == null) {
            return "匿名用户";
        }
        if (StringUtils.hasText(u.getNickname())) {
            return u.getNickname();
        }
        return StringUtils.hasText(u.getUsername()) ? u.getUsername() : "用户" + u.getId();
    }

    /**
     * 写入用户行为：社区互动反哺推荐算法
     */
    private void recordBehavior(Long userId, Long productId, String type) {
        try {
            UserBehavior b = new UserBehavior();
            b.setUserId(userId);
            b.setProductId(productId);
            b.setBehaviorType(type);
            behaviorMapper.insert(b);
        } catch (Exception e) {
            // 行为记录失败不应阻断主流程
            log.warn("记录社区行为失败 userId={} productId={} type={}", userId, productId, type, e);
        }
    }

    private String trim(String s, int max) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
    /** 社区内容分类白名单，防止脏值写库 */
    private String normalizeCate(String cate) {
        if (!StringUtils.hasText(cate)) {
            return "ootd";
        }
        String c = cate.trim();
        if (c.equals("ootd") || c.equals("guide") || c.equals("haul")
                || c.equals("review") || c.equals("mix")) {
            return c;
        }
        return "ootd";
    }}
