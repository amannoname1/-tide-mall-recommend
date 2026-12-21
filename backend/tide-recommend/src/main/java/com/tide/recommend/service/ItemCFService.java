package com.tide.recommend.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.ItemHot;
import com.tide.common.entity.ItemSim;
import com.tide.common.entity.Product;
import com.tide.common.entity.UserBehavior;
import com.tide.recommend.mapper.ItemHotMapper;
import com.tide.recommend.mapper.ItemSimMapper;
import com.tide.recommend.mapper.ProductMapper;
import com.tide.recommend.mapper.UserBehaviorMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ItemCF 离线预计算服务。
 *
 * <h3>为什么要做离线预计算</h3>
 * 原实现采用 UserCF，每次在线请求都 {@code selectList(null)} 把全表用户行为拉进 JVM，
 * 再做 O(用户数 × 物品数) 的双重循环算 Jaccard 相似度。用户量一上来就会：
 * <ul>
 *   <li>内存暴涨、GC 频繁；</li>
 *   <li>响应时间随用户规模线性恶化；</li>
 *   <li>新用户没有邻居时整个协同过滤分支直接失效。</li>
 * </ul>
 *
 * <h3>本实现的三点改进</h3>
 * <ol>
 *   <li><b>换成 ItemCF</b>：物品数量通常远小于用户数，且相似度矩阵稳定，
 *       可离线算好存库，在线只做 O(1) 查表。新用户只要产生一次点击就能立刻命中推荐。</li>
 *   <li><b>引入时间衰减</b>：用户半年前的行为不该和昨天的行为等权。
 *       采用指数衰减 {@code e^(-λΔt)}，λ 默认 0.05（半衰期约 14 天）。</li>
 *   <li><b>归一化相似度</b>：用余弦相似度替代 Jaccard，并做热门物品惩罚，
 *       避免"爆款和所有商品都相似"的退化。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ItemCFService {

    private final ProductMapper productMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final ItemSimMapper itemSimMapper;
    private final ItemHotMapper itemHotMapper;

    /** 时间衰减系数 λ：半衰期 = ln2 / λ ≈ 13.9 天 */
    private static final double LAMBDA = 0.05;

    /** 每个物品保留的相似物品数量 */
    private static final int TOP_N_SIMILAR = 20;

    /** 相似度低于该阈值不写入，减少噪音与存储 */
    private static final double MIN_SIM_SCORE = 0.05;

    /**
     * 行为权重：购买 > 加购 > 收藏 > 浏览
     */
    private static double behaviorWeight(String type) {
        if (type == null) {
            return 0.3;
        }
        return switch (type) {
            case "purchase" -> 1.0;
            case "cart" -> 0.8;
            case "favorite" -> 0.6;
            default -> 0.3;
        };
    }

    /**
     * 时间衰减因子：越久远的行为权重越低
     */
    private static double timeDecay(LocalDateTime behaviorTime) {
        if (behaviorTime == null) {
            return 1.0;
        }
        long days = Math.max(0, Duration.between(behaviorTime, LocalDateTime.now()).toDays());
        return Math.exp(-LAMBDA * days);
    }

    /**
     * 计算"用户 → 物品 → 加权分"矩阵。
     * 同一用户对同一物品的多次行为累加，并乘以时间衰减。
     */
    private Map<Long, Map<Long, Double>> buildUserItemMatrix(List<UserBehavior> behaviors) {
        Map<Long, Map<Long, Double>> matrix = new HashMap<>();
        for (UserBehavior b : behaviors) {
            if (b.getUserId() == null || b.getProductId() == null) {
                continue;
            }
            double w = behaviorWeight(b.getBehaviorType()) * timeDecay(b.getCreatedAt());
            matrix.computeIfAbsent(b.getUserId(), k -> new HashMap<>())
                    .merge(b.getProductId(), w, Double::sum);
        }
        return matrix;
    }

    /**
     * 离线预计算：ItemCF 相似度矩阵 + 商品热度分。
     * 由定时任务触发，也可通过管理端接口手动触发。
     *
     * @param daysWindow 只统计最近 N 天的行为（0 表示不限）
     * @return 统计信息
     */
    @Transactional
    public Map<String, Object> precompute(int daysWindow) {
        long start = System.currentTimeMillis();

        LambdaQueryWrapper<UserBehavior> qw = new LambdaQueryWrapper<>();
        if (daysWindow > 0) {
            qw.ge(UserBehavior::getCreatedAt, LocalDateTime.now().minusDays(daysWindow));
        }
        List<UserBehavior> behaviors = behaviorMapper.selectList(qw);

        Map<Long, Map<Long, Double>> userItem = buildUserItemMatrix(behaviors);

        // ---- 1) 构建物品-用户倒排表，并计算物品向量模长 ----
        Map<Long, Map<Long, Double>> itemUser = new HashMap<>();
        for (Map.Entry<Long, Map<Long, Double>> e : userItem.entrySet()) {
            Long userId = e.getKey();
            for (Map.Entry<Long, Double> iw : e.getValue().entrySet()) {
                itemUser.computeIfAbsent(iw.getKey(), k -> new HashMap<>())
                        .put(userId, iw.getValue());
            }
        }

        Map<Long, Double> itemNorm = new HashMap<>();
        for (Map.Entry<Long, Map<Long, Double>> e : itemUser.entrySet()) {
            double sumSq = e.getValue().values().stream().mapToDouble(v -> v * v).sum();
            itemNorm.put(e.getKey(), Math.sqrt(sumSq));
        }

        // ---- 2) 两两计算余弦相似度 ----
        // 热门物品惩罚：分母加上 popularity 的幂，抑制"爆款与万物皆相似"
        Map<Long, Double> itemPopularity = new HashMap<>();
        itemUser.forEach((itemId, users) -> itemPopularity.put(itemId, (double) users.size()));

        List<Long> itemIds = new ArrayList<>(itemUser.keySet());
        List<ItemSim> simRows = new ArrayList<>();

        for (int i = 0; i < itemIds.size(); i++) {
            Long a = itemIds.get(i);
            Map<Long, Double> usersA = itemUser.get(a);
            double normA = itemNorm.getOrDefault(a, 0.0);
            if (normA == 0) {
                continue;
            }

            List<ItemSim> candidates = new ArrayList<>();
            for (int j = 0; j < itemIds.size(); j++) {
                if (i == j) {
                    continue;
                }
                Long b = itemIds.get(j);
                double normB = itemNorm.getOrDefault(b, 0.0);
                if (normB == 0) {
                    continue;
                }

                // 求共同用户上的点积
                Map<Long, Double> usersB = itemUser.get(b);
                Map<Long, Double> small = usersA.size() <= usersB.size() ? usersA : usersB;
                Map<Long, Double> large = small == usersA ? usersB : usersA;

                double dot = 0;
                for (Map.Entry<Long, Double> e : small.entrySet()) {
                    Double other = large.get(e.getKey());
                    if (other != null) {
                        dot += e.getValue() * other;
                    }
                }
                if (dot <= 0) {
                    continue;
                }

                double cosine = dot / (normA * normB);
                // 热门惩罚：物品越流行，相似度打折越多
                double penalty = 1.0 / (1.0 + Math.log1p(itemPopularity.getOrDefault(b, 1.0)));
                double score = cosine * (0.5 + 0.5 * penalty);

                if (score >= MIN_SIM_SCORE) {
                    ItemSim row = new ItemSim();
                    row.setItemId(a);
                    row.setSimilarId(b);
                    row.setScore(BigDecimal.valueOf(score).setScale(6, RoundingMode.HALF_UP));
                    candidates.add(row);
                }
            }

            candidates.sort((x, y) -> y.getScore().compareTo(x.getScore()));
            simRows.addAll(candidates.stream().limit(TOP_N_SIMILAR).toList());
        }

        // ---- 3) 全量重建相似度矩阵（先清后插，保证数据不残留）----
        itemSimMapper.delete(null);
        for (ItemSim row : simRows) {
            itemSimMapper.insert(row);
        }

        // ---- 4) 计算含时间衰减的商品热度分 ----
        Map<Long, Double> hotMap = new HashMap<>();
        for (Map.Entry<Long, Map<Long, Double>> e : itemUser.entrySet()) {
            // 该物品被所有用户加权行为的总和
            hotMap.put(e.getKey(), e.getValue().values().stream().mapToDouble(Double::doubleValue).sum());
        }
        // 叠加销量作为基础热度（无行为数据的新品也能有分）
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getStatus, 1));
        for (Product p : products) {
            double salesPart = p.getSales() == null ? 0 : p.getSales() / 1000.0;
            double hotPart = (p.getIsHot() != null && p.getIsHot() == 1) ? 0.5 : 0;
            hotMap.merge(p.getId(), salesPart + hotPart, Double::sum);
        }

        itemHotMapper.delete(null);
        for (Map.Entry<Long, Double> e : hotMap.entrySet()) {
            ItemHot hot = new ItemHot();
            hot.setItemId(e.getKey());
            hot.setHotScore(BigDecimal.valueOf(e.getValue()).setScale(6, RoundingMode.HALF_UP));
            itemHotMapper.insert(hot);
        }

        long cost = System.currentTimeMillis() - start;
        Map<String, Object> stat = new LinkedHashMap<>();
        stat.put("behaviorCount", behaviors.size());
        stat.put("userCount", userItem.size());
        stat.put("itemCount", itemUser.size());
        stat.put("simRowCount", simRows.size());
        stat.put("hotItemCount", hotMap.size());
        stat.put("costMs", cost);
        log.info("ItemCF 离线预计算完成: {}", stat);
        return stat;
    }

    /**
     * 在线查询：取某商品的 Top-K 相似商品（查表，O(1)）
     */
    public List<Map.Entry<Long, Double>> similarItems(Long itemId, int limit) {
        List<ItemSim> rows = itemSimMapper.selectList(
                new LambdaQueryWrapper<ItemSim>()
                        .eq(ItemSim::getItemId, itemId)
                        .orderByDesc(ItemSim::getScore)
                        .last("LIMIT " + limit));
        return rows.stream()
                .map(r -> Map.entry(r.getSimilarId(), r.getScore().doubleValue()))
                .toList();
    }

    /**
     * 基于用户历史行为的 ItemCF 推荐：取其交互过的物品的相似物品并加权聚合。
     * 新用户只要有一次行为即可命中（相较 UserCF 的冷启动优势）。
     */
    public Map<Long, Double> recommendByUserHistory(Long userId, Set<Long> excludeItems, int limit) {
        List<UserBehavior> behaviors = behaviorMapper.selectList(
                new LambdaQueryWrapper<UserBehavior>().eq(UserBehavior::getUserId, userId));
        if (behaviors.isEmpty()) {
            return Map.of();
        }

        // 用户对各物品的偏好强度（含时间衰减）
        Map<Long, Double> pref = new HashMap<>();
        for (UserBehavior b : behaviors) {
            double w = behaviorWeight(b.getBehaviorType()) * timeDecay(b.getCreatedAt());
            pref.merge(b.getProductId(), w, Double::sum);
        }

        Map<Long, Double> scores = new HashMap<>();
        for (Map.Entry<Long, Double> e : pref.entrySet()) {
            Long itemId = e.getKey();
            double userPref = e.getValue();
            for (Map.Entry<Long, Double> sim : similarItems(itemId, TOP_N_SIMILAR)) {
                Long target = sim.getKey();
                if (excludeItems != null && excludeItems.contains(target)) {
                    continue;
                }
                scores.merge(target, userPref * sim.getValue(), Double::sum);
            }
        }

        if (scores.isEmpty()) {
            return Map.of();
        }

        // 归一化到 [0,1]
        double max = scores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (max <= 0) {
            return Map.of();
        }
        Map<Long, Double> result = new HashMap<>();
        scores.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(limit)
                .forEach(en -> result.put(en.getKey(), en.getValue() / max));
        return result;
    }

    /**
     * 读取预计算好的热度分
     */
    public Map<Long, Double> hotScoresFromDb() {
        List<ItemHot> list = itemHotMapper.selectList(null);
        if (list.isEmpty()) {
            return Map.of();
        }
        double max = list.stream().mapToDouble(h -> h.getHotScore().doubleValue()).max().orElse(1);
        return list.stream().collect(Collectors.toMap(
                ItemHot::getItemId,
                h -> max <= 0 ? 0 : h.getHotScore().doubleValue() / max));
    }

    /**
     * 判断离线矩阵是否已就绪（供在线服务降级判断）
     */
    public boolean isPrecomputed() {
        Long c = itemSimMapper.selectCount(null);
        return c != null && c > 0;
    }
}