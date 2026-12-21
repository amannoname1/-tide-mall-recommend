package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Order;
import com.tide.common.entity.OrderItem;
import com.tide.common.entity.Product;
import com.tide.common.entity.Review;
import com.tide.common.entity.ReviewVote;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.order.util.ContentGuard;
import com.tide.order.mapper.OrderItemMapper;
import com.tide.order.mapper.OrderMapper;
import com.tide.order.mapper.ProductMapper;
import com.tide.order.mapper.ReviewMapper;
import com.tide.order.mapper.ReviewVoteMapper;
import com.tide.order.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品评价服务。
 *
 * <h3>防刷评设计</h3>
 * <ol>
 *   <li><b>必须真实购买</b>：评价要绑定 orderId，且该订单属于当前用户、
 *       状态为已支付/已完成、且订单里确实含此商品；</li>
 *   <li><b>一单一评</b>：唯一索引 (user_id, order_id, product_id) 兜底，
 *       应用层也先查一次给出友好提示；</li>
 *   <li><b>评分范围校验</b>：1-5 星，非法值直接拒绝。</li>
 * </ol>
 *
 * <h3>评分聚合</h3>
 * 评价写入后立即重算商品的 rating_avg / rating_count。
 * 这两个字段是冗余的，好处是商品列表和详情页无需每次做聚合查询。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final ReviewVoteMapper reviewVoteMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;

    /** 订单允许评价的状态：1 已支付待发货 / 2 已发货 / 3 已完成 */
    private static final List<Integer> REVIEWABLE_STATUS = List.of(1, 2, 3);

    /**
     * 发布评价
     */
    @Transactional
    public Map<String, Object> create(Long userId, Long orderId, Long productId,
                                      Integer rating, String content, String images) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (userId == null || orderId == null || productId == null) {
            throw new BizException(400, "参数不完整");
        }
        if (rating == null || rating < 1 || rating > 5) {
            throw new BizException(400, "评分需在 1-5 星之间");
        }

        // 内容文明性检查：含脏话、人身攻击的评价不予发布
        List<String> bad = ContentGuard.findViolations(content);
        if (!bad.isEmpty()) {
            throw new BizException(400, "评价包含不文明用语，请修改后再提交");
        }

        // 1) 校验订单归属与状态
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(400, "订单不存在或无权评价");
        }
        if (!REVIEWABLE_STATUS.contains(order.getStatus())) {
            throw new BizException(400, "该订单当前状态不可评价，请先完成支付");
        }

        // 2) 校验订单里确实包含该商品
        Long itemCount = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getProductId, productId));
        if (itemCount == null || itemCount == 0) {
            throw new BizException(400, "该订单不包含此商品");
        }

        // 3) 一单一评
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getUserId, userId)
                .eq(Review::getOrderId, orderId)
                .eq(Review::getProductId, productId));
        if (exists != null && exists > 0) {
            throw new BizException(400, "你已评价过该商品，感谢反馈");
        }

        // 4) 写入
        User u = userMapper.selectById(userId);
        Review r = new Review();
        r.setProductId(productId);
        r.setUserId(userId);
        r.setOrderId(orderId);
        r.setRating(rating);
        r.setContent(trim(content, 1000));
        r.setImages(trim(images, 500));
        r.setStyleTag(u != null ? u.getStyleTags() : null);
        r.setHelpful(0);
        r.setCreatedAt(LocalDateTime.now());
        reviewMapper.insert(r);

        // 5) 重算商品评分
        refreshProductRating(productId);

        log.info("用户 {} 评价商品 {}：{}星", userId, productId, rating);

        result.put("success", true);
        result.put("message", "评价成功，感谢你的反馈");
        result.put("reviewId", r.getId());
        return result;
    }

    /**
     * 商品评价列表
     *
     * @param ratingFilter 只看某星级，null 表示全部
     */
    public Map<String, Object> listByProduct(Long productId, Integer ratingFilter, int page, int size,
                                             Long currentUserId) {
        Map<String, Object> out = new LinkedHashMap<>();

        LambdaQueryWrapper<Review> qw = new LambdaQueryWrapper<Review>()
                .eq(Review::getProductId, productId);
        if (ratingFilter != null && ratingFilter >= 1 && ratingFilter <= 5) {
            qw.eq(Review::getRating, ratingFilter);
        }
        qw.orderByDesc(Review::getCreatedAt);

        Long total = reviewMapper.selectCount(qw);
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        qw.last("LIMIT " + ((p - 1) * s) + ", " + s);

        List<Review> rows = reviewMapper.selectList(qw);

        // 补上用户昵称/头像
        List<Map<String, Object>> list = new ArrayList<>();
        for (Review r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("rating", r.getRating());
            m.put("content", r.getContent());
            m.put("images", r.getImages());
            m.put("styleTag", r.getStyleTag());
            m.put("reply", r.getReply());
            m.put("replyAt", r.getReplyAt());
            m.put("helpful", r.getHelpful() == null ? 0 : r.getHelpful());
                m.put("unhelpful", r.getUnhelpful() == null ? 0 : r.getUnhelpful());
                // 当前用户对这条评价投过什么票：1 有用 / -1 没用 / null 没投过
                Integer myVote = null;
                if (currentUserId != null) {
                    ReviewVote mv = reviewVoteMapper.selectOne(
                            new LambdaQueryWrapper<ReviewVote>()
                                    .eq(ReviewVote::getReviewId, r.getId())
                                    .eq(ReviewVote::getUserId, currentUserId)
                                    .last("LIMIT 1"));
                    myVote = mv == null ? null : mv.getVote();
                }
                m.put("myVote", myVote);
            m.put("createdAt", r.getCreatedAt());
            User u = userMapper.selectById(r.getUserId());
            m.put("userName", u != null
                    ? (StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername())
                    : "匿名用户");
            m.put("avatar", u != null ? u.getAvatar() : null);
            list.add(m);
        }

        out.put("list", list);
        out.put("total", total);
        out.put("summary", summary(productId));
        return out;
    }

    /**
     * 评分汇总：平均分 + 各星级数量 + 好评率
     */
    public Map<String, Object> summary(Long productId) {
        Map<String, Object> m = new LinkedHashMap<>();

        List<Review> all = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getProductId, productId));

        int count = all.size();
        m.put("count", count);
        if (count == 0) {
            m.put("avg", null);
            m.put("goodRate", null);
            m.put("dist", List.of(0, 0, 0, 0, 0));
            return m;
        }

        int sum = 0;
        int good = 0;
        int[] dist = new int[5]; // index 0 => 1星
        for (Review r : all) {
            int rt = r.getRating() == null ? 0 : r.getRating();
            sum += rt;
            if (rt >= 4) {
                good++;
            }
            if (rt >= 1 && rt <= 5) {
                dist[rt - 1]++;
            }
        }

        BigDecimal avg = BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
        m.put("avg", avg);
        // 好评率 = 4-5 星占比
        m.put("goodRate", Math.round(good * 100.0 / count));
        List<Integer> d = new ArrayList<>();
        for (int i = 4; i >= 0; i--) {
            d.add(dist[i]); // 5星在前
        }
        m.put("dist", d);
        return m;
    }

    /**
     * 我的评价
     */
    public List<Map<String, Object>> myReviews(Long userId) {
        List<Review> rows = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getUserId, userId)
                .orderByDesc(Review::getCreatedAt)
                .last("LIMIT 50"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Review r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            Product p = productMapper.selectById(r.getProductId());
            m.put("id", r.getId());
            m.put("productId", r.getProductId());
            m.put("productName", p != null ? p.getName() : "已下架商品");
            m.put("productImage", p != null ? p.getImage() : null);
            m.put("rating", r.getRating());
            m.put("content", r.getContent());
            m.put("createdAt", r.getCreatedAt());
            out.add(m);
        }
        return out;
    }

    /**
     * 该订单中哪些商品已评价（前端用来决定是否显示"去评价"）
     */
    public List<Long> reviewedProductIds(Long userId, Long orderId) {
        List<Review> rows = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getUserId, userId)
                .eq(Review::getOrderId, orderId));
        List<Long> ids = new ArrayList<>();
        for (Review r : rows) {
            ids.add(r.getProductId());
        }
        return ids;
    }

    /**
     * 管理员回复评价
     */
    @Transactional
    public Map<String, Object> reply(Long reviewId, String reply) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (!StringUtils.hasText(reply)) {
            throw new BizException(400, "回复内容不能为空");
        }
        Review r = reviewMapper.selectById(reviewId);
        if (r == null) {
            throw new BizException(400, "评价不存在");
        }
        reviewMapper.update(null, new LambdaUpdateWrapper<Review>()
                .eq(Review::getId, reviewId)
                .set(Review::getReply, reply.trim())
                .set(Review::getReplyAt, LocalDateTime.now()));
        out.put("success", true);
        out.put("message", "回复成功");
        return out;
    }

    /**
     * 对评价投票（有用 / 没用）。
     *
     * <p>规则：
     * <ul>
     *   <li>再点同一个按钮 = 取消投票；</li>
     *   <li>点另一个按钮 = 切换（比如从"有用"改成"没用"）；</li>
     *   <li>一人一票，不能重复累加。</li>
     * </ul>
     *
     * @param vote 1 有用，-1 没用
     */
    @Transactional
    public Map<String, Object> vote(Long reviewId, Long userId, int vote) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        if (vote != ReviewVote.USEFUL && vote != ReviewVote.USELESS) {
            throw new BizException(400, "投票类型不合法");
        }
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException(404, "评价不存在");
        }
        if (review.getUserId() != null && review.getUserId().equals(userId)) {
            throw new BizException(400, "不能给自己的评价投票");
        }

        // ---------- 第一步：锁定历史基线 ----------
        // 基线 = 引入投票表之前的票数。必须在投票变更前算，
        // 否则本次这一票会被误当成历史数据，导致数字对不上。
        int baseHelpful;
        int baseUnhelpful;
        if (review.getBaseHelpful() != null) {
            baseHelpful = review.getBaseHelpful();
            baseUnhelpful = review.getBaseUnhelpful() == null ? 0 : review.getBaseUnhelpful();
        } else {
            // 此刻投票表里还没有本次这一票，可以直接反推
            long existUseful = reviewVoteMapper.selectCount(new LambdaQueryWrapper<ReviewVote>()
                    .eq(ReviewVote::getReviewId, reviewId)
                    .eq(ReviewVote::getVote, ReviewVote.USEFUL));
            long existUseless = reviewVoteMapper.selectCount(new LambdaQueryWrapper<ReviewVote>()
                    .eq(ReviewVote::getReviewId, reviewId)
                    .eq(ReviewVote::getVote, ReviewVote.USELESS));
            int curHelpful = review.getHelpful() == null ? 0 : review.getHelpful();
            int curUnhelpful = review.getUnhelpful() == null ? 0 : review.getUnhelpful();
            baseHelpful = (int) Math.max(0, curHelpful - existUseful);
            baseUnhelpful = (int) Math.max(0, curUnhelpful - existUseless);
        }

        // ---------- 第二步：变更投票 ----------
        ReviewVote existing = reviewVoteMapper.selectOne(
                new LambdaQueryWrapper<ReviewVote>()
                        .eq(ReviewVote::getReviewId, reviewId)
                        .eq(ReviewVote::getUserId, userId)
                        .last("LIMIT 1"));

        Integer myVote;
        if (existing == null) {
            ReviewVote v = new ReviewVote();
            v.setReviewId(reviewId);
            v.setUserId(userId);
            v.setVote(vote);
            v.setCreatedAt(LocalDateTime.now());
            v.setUpdatedAt(LocalDateTime.now());
            reviewVoteMapper.insert(v);
            myVote = vote;
        } else if (existing.getVote() != null && existing.getVote() == vote) {
            reviewVoteMapper.deleteById(existing.getId());
            myVote = null;
        } else {
            reviewVoteMapper.update(null, new LambdaUpdateWrapper<ReviewVote>()
                    .eq(ReviewVote::getId, existing.getId())
                    .set(ReviewVote::getVote, vote)
                    .set(ReviewVote::getUpdatedAt, LocalDateTime.now()));
            myVote = vote;
        }

        // ---------- 第三步：算展示值 = 基线 + 当前投票数 ----------
        long usefulNow = reviewVoteMapper.selectCount(new LambdaQueryWrapper<ReviewVote>()
                .eq(ReviewVote::getReviewId, reviewId)
                .eq(ReviewVote::getVote, ReviewVote.USEFUL));
        long uselessNow = reviewVoteMapper.selectCount(new LambdaQueryWrapper<ReviewVote>()
                .eq(ReviewVote::getReviewId, reviewId)
                .eq(ReviewVote::getVote, ReviewVote.USELESS));

        int finalHelpful = baseHelpful + (int) usefulNow;
        int finalUnhelpful = baseUnhelpful + (int) uselessNow;

        reviewMapper.update(null, new LambdaUpdateWrapper<Review>()
                .eq(Review::getId, reviewId)
                .set(Review::getHelpful, finalHelpful)
                .set(Review::getUnhelpful, finalUnhelpful)
                .set(Review::getBaseHelpful, baseHelpful)
                .set(Review::getBaseUnhelpful, baseUnhelpful));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("helpful", finalHelpful);
        out.put("unhelpful", finalUnhelpful);
        out.put("myVote", myVote);
        out.put("message", myVote == null ? "已取消"
                : (myVote == ReviewVote.USEFUL ? "已标记有用" : "已标记没用"));
        return out;
    }

    /**
     * 重算并回写商品评分
     */
    private void refreshProductRating(Long productId) {
        List<Review> all = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getProductId, productId));
        if (all.isEmpty()) {
            return;
        }
        int sum = 0;
        for (Review r : all) {
            sum += r.getRating() == null ? 0 : r.getRating();
        }
        BigDecimal avg = BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(all.size()), 2, RoundingMode.HALF_UP);

        Product upd = new Product();
        upd.setId(productId);
        upd.setRatingAvg(avg);
        upd.setRatingCount(all.size());
        productMapper.updateById(upd);
    }

    private String trim(String s, int max) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
    // ==================== 评价资格检查 ====================

    /**
     * 检查当前用户能否评价某商品。
     *
     * <p>商品详情页的「写评价」入口需要先知道三件事：
     * 买过没有、有没有已完成的可评订单、是不是已经评过了。
     * 一次性返回，避免前端发多次请求。
     */
    public Map<String, Object> checkEligibility(Long userId, Long productId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("canReview", false);
        out.put("reason", "");
        out.put("orderId", null);

        if (userId == null || productId == null) {
            out.put("reason", "请先登录");
            return out;
        }

        // 1) 找该用户包含此商品的订单
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .in(Order::getStatus, REVIEWABLE_STATUS)
                .orderByDesc(Order::getCreatedAt));

        if (orders.isEmpty()) {
            out.put("bought", false);
            out.put("reason", "请购买后再评价");
            return out;
        }

        // 2) 逐单确认是否真的包含该商品，并检查是否已评
        boolean boughtThis = false;
        for (Order o : orders) {
            Long cnt = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                    .eq(OrderItem::getOrderId, o.getId())
                    .eq(OrderItem::getProductId, productId));
            if (cnt == null || cnt == 0) {
                continue;
            }
            boughtThis = true;
            Long reviewed = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                    .eq(Review::getUserId, userId)
                    .eq(Review::getOrderId, o.getId())
                    .eq(Review::getProductId, productId));
            if (reviewed != null && reviewed > 0) {
                continue;
            }
            // 找到可评价的订单
            out.put("canReview", true);
            out.put("bought", true);
            out.put("orderId", o.getId());
            out.put("orderNo", o.getOrderNo());
            out.put("reason", "");
            return out;
        }

        // 买过但都评完了 → 已评价；一单都没买到 → 请先购买
        out.put("bought", boughtThis);
        out.put("reason", boughtThis ? "你已评价过该商品" : "请购买后再评价");
        return out;
    }

    /**
     * 检查一段文字是否含不文明用语（供前端即时提示，不拦截提交）
     */
    public Map<String, Object> checkContent(String content) {
        List<String> bad = ContentGuard.findViolations(content);
        return Map.of(
                "ok", bad.isEmpty(),
                "message", bad.isEmpty() ? "" : "检测到不文明用语，请修改后再提交"
        );
    }
}
