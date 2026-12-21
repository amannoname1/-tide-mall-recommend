package com.tide.recommend.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.User;
import com.tide.common.entity.UserBehavior;
import com.tide.common.redis.CacheHelper;
import com.tide.recommend.mapper.ProductMapper;
import com.tide.recommend.mapper.RecommendationFeedbackMapper;
import com.tide.recommend.mapper.UserBehaviorMapper;
import com.tide.recommend.mapper.UserMapper;
import com.tide.recommend.vo.RecommendItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 推荐核心服务 —— 混合推荐：内容推荐 + ItemCF 协同过滤 + 时间衰减热度，加权融合。
 *
 * <h3>相较初版的关键改动</h3>
 * <ul>
 *   <li><b>协同过滤由 UserCF 改为 ItemCF</b>，并改为读离线预计算的相似度矩阵，
 *       消除原先"每次请求全表加载用户行为 + 双重循环"的性能瓶颈；</li>
 *   <li><b>引入时间衰减</b>，久远行为自然降权（见 {@link ItemCFService}）；</li>
 *   <li><b>热点结果走 Redis 缓存</b>，并做防穿透/防雪崩/防击穿；</li>
 *   <li><b>逐条推荐给出可解释理由</b>，且理由中带上真实依据（风格/相似商品名）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendService {

    /** 内容推荐基础权重 */
    private static final double W_CONTENT = 0.6;
    /** 协同过滤基础权重 */
    private static final double W_CF = 0.4;
    /** 热度兜底权重 */
    private static final double W_HOT = 0.3;

    /** 推荐结果缓存时长 */
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    /** 热门列表缓存时长 */
    private static final Duration HOT_CACHE_TTL = Duration.ofMinutes(5);

    private static final String CACHE_PREFIX_HOME = "rec:home:";
    private static final String CACHE_PREFIX_HOT = "rec:hot:";
    private static final String CACHE_PREFIX_SIMILAR = "rec:similar:";

    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final ItemCFService itemCFService;
    private final CacheHelper cacheHelper;
    private final RecommendationFeedbackMapper feedbackMapper;

    /**
     * 首页个性化推荐（混合推荐 + 冷启动 + 缓存）
     */
    public List<RecommendItem> homeRecommend(Long userId, Integer limit) {
        int size = limit == null || limit <= 0 ? 10 : Math.min(limit, 100);
        Set<Long> dismissed = userId == null ? Set.of() : feedbackMapper.dismissed(userId);
        if (!dismissed.isEmpty()) {
            return doHomeRecommend(userId, size, dismissed);
        }
        String cacheKey = CACHE_PREFIX_HOME + (userId == null ? "anon" : userId) + ":" + size;

        return cacheHelper.getWithCache(cacheKey, CACHE_TTL,
                () -> doHomeRecommend(userId, size, Set.of()));
    }

    public void dismiss(Long userId, Long productId) {
        feedbackMapper.dismiss(userId, productId);
    }

    private List<RecommendItem> doHomeRecommend(Long userId, int limit, Set<Long> dismissed) {
        List<Product> allProducts = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getStatus, 1)
                        .notIn(!dismissed.isEmpty(), Product::getId, dismissed));
        if (allProducts.isEmpty()) {
            return List.of();
        }
        User user = userId == null ? null : userMapper.selectById(userId);
        Map<Long, Product> productMap = allProducts.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        // 用户是否有明确风格偏好，决定权重分配
        boolean hasPreference = user != null && StringUtils.hasText(user.getStyleTags());
        double wContent = hasPreference ? 0.7 : W_CONTENT;
        double wCf = hasPreference ? 0.15 : W_CF;
        double wHot = hasPreference ? 0.15 : W_HOT;

        Map<Long, Double> scores = new HashMap<>();
        Map<Long, String> reasons = new HashMap<>();

        Set<Long> interacted = getInteractedProductIds(userId);

        // ---- 1) 内容推荐：依据用户明确选择的偏好标签 ----
        Map<Long, Double> contentScores = contentBased(user, interacted, productMap);
        contentScores.forEach((id, s) -> {
            scores.merge(id, s * wContent, Double::sum);
            reasons.put(id, buildContentReason(id, user, productMap));
        });

        // ---- 2) ItemCF 协同过滤：读离线相似度矩阵，O(1) 查表 ----
        if (userId != null && itemCFService.isPrecomputed()) {
            Map<Long, Double> cfScores = itemCFService.recommendByUserHistory(userId, interacted, 40);
            cfScores.forEach((id, s) -> {
                if (!productMap.containsKey(id)) {
                    return;
                }
                scores.merge(id, s * wCf, Double::sum);
                reasons.putIfAbsent(id, buildCfReason(id, userId, productMap));
            });
        }

        // ---- 3) 热度兜底（含新用户冷启动）----
        Map<Long, Double> hotScores = hotScores(allProducts);
        hotScores.forEach((id, s) -> {
            if (!scores.containsKey(id)) {
                scores.put(id, s * wHot);
                reasons.put(id, "平台热门潮牌，大家都在买");
            }
        });

        // 偏好风格商品即使交互过也保留展示
        Set<Long> preferredStyleIds = new HashSet<>();
        if (hasPreference) {
            Set<String> prefs = Set.of(user.getStyleTags().split(","));
            for (Product p : allProducts) {
                if (prefs.contains(p.getStyleTag())) {
                    preferredStyleIds.add(p.getId());
                }
            }
        }

        return assemble(scores, reasons, interacted, productMap, limit, preferredStyleIds);
    }

    /**
     * 商品详情页相似推荐：优先用 ItemCF 相似度矩阵，矩阵未就绪时降级为内容相似度
     */
    public List<RecommendItem> similar(Long productId, Integer limit) {
        int size = limit == null || limit <= 0 ? 6 : limit;
        String cacheKey = CACHE_PREFIX_SIMILAR + productId + ":" + size;
        return cacheHelper.getWithCache(cacheKey, CACHE_TTL, () -> doSimilar(productId, size));
    }

    private List<RecommendItem> doSimilar(Long productId, int limit) {
        Product target = productMapper.selectById(productId);
        if (target == null) {
            return List.of();
        }
        List<Product> all = productMapper.selectList(
                new LambdaQueryWrapper<Product>()
                        .eq(Product::getStatus, 1)
                        .ne(Product::getId, productId));
        Map<Long, Product> productMap = all.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        Map<Long, Double> scores = new HashMap<>();
        Map<Long, String> reasons = new HashMap<>();

        // 优先 ItemCF：有真实共现行为支撑，比人工规则更可信
        boolean usedCf = false;
        if (itemCFService.isPrecomputed()) {
            for (Map.Entry<Long, Double> e : itemCFService.similarItems(productId, limit * 3)) {
                if (productMap.containsKey(e.getKey())) {
                    scores.put(e.getKey(), e.getValue());
                    reasons.put(e.getKey(), "买过“" + target.getName() + "”的人也在看");
                    usedCf = true;
                }
            }
        }

        // 降级/补充：内容相似度
        for (Product p : all) {
            double s = contentSimilarity(target, p);
            if (s > 0 && !scores.containsKey(p.getId())) {
                scores.put(p.getId(), usedCf ? s * 0.6 : s);
                reasons.put(p.getId(), "与“" + target.getName() + "”风格相近");
            }
        }
        return assemble(scores, reasons, Set.of(productId), productMap, limit, Set.of());
    }

    /**
     * 风格标签推荐（冷启动：新用户按偏好标签）
     */
    public List<RecommendItem> byStyle(String styleTag, Integer limit) {
        int size = limit == null || limit <= 0 ? 10 : limit;
        List<Product> list = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .eq(Product::getStyleTag, styleTag)
                .orderByDesc(Product::getSales));
        return list.stream().limit(size).map(p ->
                new RecommendItem(p, "根据您偏好的“" + styleTag + "”风格为您推荐", 1.0)).toList();
    }

    /**
     * 热门推荐（读预计算热度分，带缓存）
     */
    public List<RecommendItem> hot(Integer limit) {
        int size = limit == null || limit <= 0 ? 8 : limit;
        String cacheKey = CACHE_PREFIX_HOT + size;
        return cacheHelper.getWithCache(cacheKey, HOT_CACHE_TTL, () -> doHot(size));
    }

    private List<RecommendItem> doHot(int limit) {
        List<Product> list = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getIsHot)
                .orderByDesc(Product::getSales)
                .last("limit " + limit));
        return list.stream().map(p ->
                new RecommendItem(p, "平台热门潮牌，销量" + p.getSales() + "件", hotScore(p))).toList();
    }

    /**
     * 手动触发离线预计算（管理端用）
     */
    public Map<String, Object> triggerPrecompute(int daysWindow) {
        Map<String, Object> stat = itemCFService.precompute(daysWindow);
        // 预计算完成后让推荐缓存整体失效，下次请求即拿到新结果
        cacheHelper.evictByPrefix("rec:");
        return stat;
    }

    // ==================== 算法实现 ====================

    /**
     * 基于内容的推荐：只根据用户在个人中心明确选择的偏好标签推荐，
     * 不把浏览历史风格自动加入偏好，避免"看过什么就一直推什么"。
     */
    private Map<Long, Double> contentBased(User user, Set<Long> interacted,
                                           Map<Long, Product> productMap) {
        Map<Long, Double> scores = new HashMap<>();
        Set<String> prefs = new HashSet<>();
        if (user != null && StringUtils.hasText(user.getStyleTags())) {
            prefs.addAll(Arrays.asList(user.getStyleTags().split(",")));
        }
        for (Product p : productMap.values()) {
            boolean isPreferredStyle = !prefs.isEmpty() && prefs.contains(p.getStyleTag());
            if (interacted.contains(p.getId()) && !isPreferredStyle) {
                continue;
            }
            double score = 0;
            if (prefs.isEmpty()) {
                score = hotScore(p) * 0.5; // 无偏好时降权兜底
            } else if (isPreferredStyle) {
                score += 1.0;
            }
            if (score > 0) {
                scores.put(p.getId(), score);
            }
        }
        return scores;
    }

    /**
     * 热度分：优先使用离线预计算（含时间衰减）的结果，未就绪时退回销量口径
     */
    private Map<Long, Double> hotScores(List<Product> products) {
        Map<Long, Double> precomputed = itemCFService.hotScoresFromDb();
        if (!precomputed.isEmpty()) {
            Map<Long, Double> map = new HashMap<>();
            for (Product p : products) {
                map.put(p.getId(), precomputed.getOrDefault(p.getId(), 0.0));
            }
            return map;
        }
        // 降级：仅按销量归一化
        Map<Long, Double> map = new HashMap<>();
        int maxSales = products.stream().mapToInt(p -> p.getSales() == null ? 0 : p.getSales()).max().orElse(1);
        for (Product p : products) {
            map.put(p.getId(), hotScore(p, maxSales));
        }
        return map;
    }

    private double hotScore(Product p, int maxSales) {
        int sales = p.getSales() == null ? 0 : p.getSales();
        return 0.7 * (maxSales == 0 ? 0 : (double) sales / maxSales)
                + (p.getIsHot() != null && p.getIsHot() == 1 ? 0.3 : 0);
    }

    private double hotScore(Product p) {
        return (p.getSales() == null ? 0 : p.getSales()) / 1000.0;
    }

    /**
     * 内容相似度：风格标签 + 品牌 + 品类 + 价格带
     */
    private double contentSimilarity(Product a, Product b) {
        double s = 0;
        if (a.getStyleTag() != null && a.getStyleTag().equals(b.getStyleTag())) {
            s += 0.5;
        }
        if (a.getBrandId() != null && a.getBrandId().equals(b.getBrandId())) {
            s += 0.2;
        }
        if (a.getCategory() != null && a.getCategory().equals(b.getCategory())) {
            s += 0.15;
        }
        if (a.getPrice() != null && b.getPrice() != null) {
            double max = Math.max(a.getPrice().doubleValue(), b.getPrice().doubleValue());
            if (max > 0) {
                double priceSim = 1 - Math.abs(a.getPrice().doubleValue() - b.getPrice().doubleValue()) / max;
                s += 0.15 * priceSim;
            }
        }
        return s;
    }

    /**
     * 用户已交互的商品ID（用于过滤"已经看过/买过"的商品，避免重复推荐）
     */
    private Set<Long> getInteractedProductIds(Long userId) {
        if (userId == null) {
            return Set.of();
        }
        return behaviorMapper.selectList(
                        new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getUserId, userId))
                .stream()
                .map(UserBehavior::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    /**
     * 推荐解释文案 —— 内容分支
     */
    private String buildContentReason(Long productId, User user, Map<Long, Product> productMap) {
        Product p = productMap.get(productId);
        if (p == null) {
            return "猜您喜欢";
        }
        if (user != null && StringUtils.hasText(user.getStyleTags())
                && Arrays.asList(user.getStyleTags().split(",")).contains(p.getStyleTag())) {
            return "根据您偏好的“" + p.getStyleTag() + "”风格推荐";
        }
        return "为您精选";
    }

    /**
     * 推荐解释文案 —— 协同过滤分支：给出具体依据，增强可解释性
     */
    private String buildCfReason(Long productId, Long userId, Map<Long, Product> productMap) {
        Product p = productMap.get(productId);
        String style = p != null && p.getStyleTag() != null ? p.getStyleTag() : "";
        return StringUtils.hasText(style)
                ? "喜欢" + style + "的用户也在关注这件"
                : "和你品味相近的用户也喜欢";
    }

    /**
     * 组装最终推荐列表：去重、过滤已交互（偏好风格商品除外）、按分数排序
     */
    private List<RecommendItem> assemble(Map<Long, Double> scores, Map<Long, String> reasons,
                                         Set<Long> exclude, Map<Long, Product> productMap,
                                         Integer limit, Set<Long> keepPreferred) {
        return scores.entrySet().stream()
                .filter(e -> !exclude.contains(e.getKey()) || keepPreferred.contains(e.getKey()))
                .filter(e -> productMap.containsKey(e.getKey()))
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(limit)
                .map(e -> new RecommendItem(productMap.get(e.getKey()),
                        reasons.getOrDefault(e.getKey(), "猜您喜欢"), e.getValue()))
                .toList();
    }
}
