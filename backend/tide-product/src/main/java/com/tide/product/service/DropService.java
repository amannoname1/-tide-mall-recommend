package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Drop;
import com.tide.common.entity.DropParticipant;
import com.tide.common.entity.Product;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.DropMapper;
import com.tide.product.mapper.DropParticipantMapper;
import com.tide.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 限量发售（Drop）服务。
 *
 * <h3>为什么要改</h3>
 * 原实现 {@code participate()} 是"先查是否已参与 → 再插入"的两步操作，
 * 二者之间没有原子性保证。潮牌限量发售恰恰是瞬时高并发场景，
 * 会出现：同一用户重复中签、实际参与数超过发售名额。
 *
 * <h3>改造方案</h3>
 * 用 Redis + Lua 脚本把"查重 + 扣名额 + 记录用户"合并成一次原子操作
 * （Redis 单线程执行 Lua，天然互斥），彻底消除竞态。
 * Redis 不可用时自动降级为数据库唯一索引 + 行锁的保守实现，保证功能可用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DropService {

    private final DropMapper dropMapper;
    private final DropParticipantMapper participantMapper;
    private final ProductMapper productMapper;
    private final StringRedisTemplate redisTemplate;
    private final com.tide.product.mapper.UserMapper userMapper;

    private static final String STOCK_KEY = "tide:drop:stock:";
    private static final String USERS_KEY = "tide:drop:users:";

    /** 参与结果 */
    private static final long OK = 1L;
    private static final long DUPLICATE = 0L;
    private static final long SOLD_OUT = -1L;
    private static final long NOT_INIT = -2L;

    private volatile DefaultRedisScript<Long> participateScript;

    /**
     * 加载 Lua 脚本（懒加载并缓存，避免每次请求都读文件）
     */
    private DefaultRedisScript<Long> script() {
        if (participateScript == null) {
            synchronized (this) {
                if (participateScript == null) {
                    DefaultRedisScript<Long> s = new DefaultRedisScript<>();
                    s.setScriptSource(new ResourceScriptSource(
                            new ClassPathResource("lua/drop_participate.lua")));
                    s.setResultType(Long.class);
                    participateScript = s;
                }
            }
        }
        return participateScript;
    }

    /**
     * 获取发售列表（带商品信息 + 实时剩余名额）
     */
    public List<Map<String, Object>> list(Integer status) {
        LambdaQueryWrapper<Drop> qw = new LambdaQueryWrapper<>();
        if (status != null) {
            qw.eq(Drop::getStatus, status);
        }
        qw.orderByDesc(Drop::getStartTime);
        List<Drop> drops = dropMapper.selectList(qw);

        Set<Long> productIds = drops.stream().map(Drop::getProductId).collect(Collectors.toSet());
        Map<Long, Product> productMap = new HashMap<>();
        if (!productIds.isEmpty()) {
            productMapper.selectBatchIds(productIds).forEach(p -> productMap.put(p.getId(), p));
        }

        return drops.stream().map(d -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", d.getId());
            m.put("productId", d.getProductId());
            m.put("title", d.getTitle());
            m.put("status", d.getStatus());
            m.put("startTime", d.getStartTime());
            m.put("endTime", d.getEndTime());
            m.put("drawTime", d.getDrawTime());
            m.put("totalStock", d.getTotalStock());
            m.put("participantCount", d.getParticipantCount());
            // 实时剩余名额（Redis 为准，未初始化则回退到总数-已参与数）
            m.put("remainStock", remainStock(d));
            Product p = productMap.get(d.getProductId());
            if (p != null) {
                m.put("productName", p.getName());
                m.put("productImage", p.getImage());
                m.put("productPrice", p.getPrice());
                m.put("styleTag", p.getStyleTag());
            }
            return m;
        }).collect(Collectors.toList());
    }

    /**
     * 查询发售详情
     */
    public Drop getById(Long dropId) {
        return dropMapper.selectById(dropId);
    }

    /**
     * 查询实时剩余名额
     */
    public int remainStock(Drop drop) {
        try {
            String v = redisTemplate.opsForValue().get(STOCK_KEY + drop.getId());
            if (v != null) {
                return Math.max(0, Integer.parseInt(v));
            }
        } catch (Exception e) {
            log.warn("读取 Redis 名额失败，回退数据库口径: dropId={}", drop.getId());
        }
        int total = drop.getTotalStock() == null ? 0 : drop.getTotalStock();
        int used = drop.getParticipantCount() == null ? 0 : drop.getParticipantCount();
        return Math.max(0, total - used);
    }

    /**
     * 初始化发售名额到 Redis（活动开始/服务启动时调用）
     */
    public void initStock(Long dropId) {
        Drop drop = dropMapper.selectById(dropId);
        if (drop == null) {
            return;
        }
        try {
            int total = drop.getTotalStock() == null ? 0 : drop.getTotalStock();
            int used = drop.getParticipantCount() == null ? 0 : drop.getParticipantCount();
            int remain = Math.max(0, total - used);
            redisTemplate.opsForValue().set(STOCK_KEY + dropId, String.valueOf(remain), Duration.ofDays(30));
            // 把已参与用户回填进集合，保证重启后幂等判断依然准确
            List<DropParticipant> parts = participantMapper.selectList(
                    new LambdaQueryWrapper<DropParticipant>().eq(DropParticipant::getDropId, dropId));
            if (!parts.isEmpty()) {
                String[] ids = parts.stream()
                        .map(p -> String.valueOf(p.getUserId()))
                        .toArray(String[]::new);
                redisTemplate.opsForSet().add(USERS_KEY + dropId, ids);
            }
            log.info("发售名额初始化完成: dropId={}, remain={}", dropId, remain);
        } catch (Exception e) {
            log.warn("发售名额初始化失败（将走数据库降级逻辑）: dropId={}", dropId, e);
        }
    }

    /**
     * 参与抽签 —— Redis + Lua 原子实现
     *
     * @return 参与结果说明
     */
    public Map<String, Object> participateV2(Long dropId, Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Drop drop = dropMapper.selectById(dropId);
        if (drop == null) {
            result.put("success", false);
            result.put("message", "发售活动不存在");
            return result;
        }
        if (drop.getStatus() == null || drop.getStatus() != 1) {
            result.put("success", false);
            result.put("message", drop.getStatus() != null && drop.getStatus() == 2
                    ? "本次活动已结束" : "活动尚未开始");
            return result;
        }

        long code;
        try {
            code = redisTemplate.execute(script(),
                    List.of(STOCK_KEY + dropId, USERS_KEY + dropId),
                    String.valueOf(userId),
                    String.valueOf(Duration.ofDays(30).toSeconds()));
        } catch (Exception e) {
            log.error("Lua 脚本执行失败，降级到数据库实现: dropId={}, userId={}", dropId, userId, e);
            return participateFallback(dropId, userId);
        }

        if (code == NOT_INIT) {
            // 缓存未初始化（例如服务刚重启），初始化后重试一次
            initStock(dropId);
            try {
                code = redisTemplate.execute(script(),
                        List.of(STOCK_KEY + dropId, USERS_KEY + dropId),
                        String.valueOf(userId),
                        String.valueOf(Duration.ofDays(30).toSeconds()));
            } catch (Exception e) {
                return participateFallback(dropId, userId);
            }
        }

        if (code == DUPLICATE) {
            result.put("success", false);
            result.put("message", "您已经参与过本次活动，请等待开奖");
            result.put("remainStock", remainStock(drop));
            return result;
        }
        if (code == SOLD_OUT) {
            result.put("success", false);
            result.put("message", "名额已满，下次早点来");
            result.put("remainStock", 0);
            return result;
        }
        if (code != OK) {
            return participateFallback(dropId, userId);
        }

        // 原子扣减成功后再落库：数据库写入失败也不会造成超卖，
        // 因为名额已在 Redis 侧扣掉，宁可少卖不可超卖。
        try {
            saveParticipant(dropId, userId);
        } catch (Exception e) {
            log.error("参与记录落库失败: dropId={}, userId={}", dropId, userId, e);
        }

        result.put("success", true);
        result.put("message", "参与成功，请等待开奖");
        result.put("remainStock", remainStock(drop));
        return result;
    }

    /**
     * 兼容旧接口：返回布尔值
     */
    public boolean participate(Long dropId, Long userId) {
        Object ok = participateV2(dropId, userId).get("success");
        return Boolean.TRUE.equals(ok);
    }

    /**
     * 落库：写入参与记录并累加参与人数。
     * 依赖 uk_drop_user 唯一索引兜底，重复插入会被拦截。
     */
    @Transactional
    public void saveParticipant(Long dropId, Long userId) {
        Long exists = participantMapper.selectCount(
                new LambdaQueryWrapper<DropParticipant>()
                        .eq(DropParticipant::getDropId, dropId)
                        .eq(DropParticipant::getUserId, userId));
        if (exists != null && exists > 0) {
            return;
        }
        DropParticipant p = new DropParticipant();
        p.setDropId(dropId);
        p.setUserId(userId);
        p.setIsWinner(0);
        p.setCreatedAt(LocalDateTime.now());
        participantMapper.insert(p);

        dropMapper.update(null,
                new LambdaUpdateWrapper<Drop>()
                        .eq(Drop::getId, dropId)
                        .setSql("participant_count = participant_count + 1"));
    }

    /**
     * 降级实现：Redis 不可用时使用数据库唯一索引保证不重复，名额用条件更新保证不超卖。
     */
    @Transactional
    public Map<String, Object> participateFallback(Long dropId, Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Drop drop = dropMapper.selectById(dropId);
        if (drop == null || drop.getStatus() == null || drop.getStatus() != 1) {
            result.put("success", false);
            result.put("message", "活动不可参与");
            return result;
        }

        Long exists = participantMapper.selectCount(
                new LambdaQueryWrapper<DropParticipant>()
                        .eq(DropParticipant::getDropId, dropId)
                        .eq(DropParticipant::getUserId, userId));
        if (exists != null && exists > 0) {
            result.put("success", false);
            result.put("message", "您已经参与过本次活动，请等待开奖");
            return result;
        }

        // 条件更新：只有 participant_count < total_stock 时才 +1，由数据库保证原子性
        int updated = dropMapper.update(null,
                new LambdaUpdateWrapper<Drop>()
                        .eq(Drop::getId, dropId)
                        .apply("participant_count < total_stock")
                        .setSql("participant_count = participant_count + 1"));
        if (updated == 0) {
            result.put("success", false);
            result.put("message", "名额已满，下次早点来");
            return result;
        }

        DropParticipant p = new DropParticipant();
        p.setDropId(dropId);
        p.setUserId(userId);
        p.setIsWinner(0);
        p.setCreatedAt(LocalDateTime.now());
        participantMapper.insert(p);

        result.put("success", true);
        result.put("message", "参与成功，请等待开奖");
        result.put("remainStock", remainStock(drop));
        return result;
    }

    /**
     * 检查用户是否已参与
     */
    public boolean hasParticipated(Long dropId, Long userId) {
        try {
            Boolean in = redisTemplate.opsForSet()
                    .isMember(USERS_KEY + dropId, String.valueOf(userId));
            if (Boolean.TRUE.equals(in)) {
                return true;
            }
        } catch (Exception e) {
            log.warn("Redis 查询参与状态失败，回退数据库: dropId={}", dropId);
        }
        Long count = participantMapper.selectCount(
                new LambdaQueryWrapper<DropParticipant>()
                        .eq(DropParticipant::getDropId, dropId)
                        .eq(DropParticipant::getUserId, userId));
        return count != null && count > 0;
    }

    /**
     * 获取用户的抽签记录
     */
    public List<Map<String, Object>> myDrops(Long userId) {
        List<DropParticipant> participants = participantMapper.selectList(
                new LambdaQueryWrapper<DropParticipant>()
                        .eq(DropParticipant::getUserId, userId)
                        .orderByDesc(DropParticipant::getCreatedAt));
        if (participants.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> dropIds = participants.stream().map(DropParticipant::getDropId).collect(Collectors.toSet());
        Map<Long, Drop> dropMap = dropMapper.selectBatchIds(dropIds).stream()
                .collect(Collectors.toMap(Drop::getId, d -> d));

        return participants.stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("dropId", p.getDropId());
            m.put("isWinner", p.getIsWinner());
            m.put("participatedAt", p.getCreatedAt());
            Drop d = dropMap.get(p.getDropId());
            if (d != null) {
                m.put("title", d.getTitle());
                m.put("status", d.getStatus());
                m.put("drawTime", d.getDrawTime());
                m.put("totalStock", d.getTotalStock());
            }
            return m;
        }).collect(Collectors.toList());
    }

    /**
     * 开奖：从参与者中随机抽取 totalStock 名中签。
     * 使用安全随机源，避免固定种子导致的"可预测中签"。
     */
    @Transactional
    public int draw(Long dropId) {
        Drop drop = dropMapper.selectById(dropId);
        if (drop == null || drop.getStatus() == null || drop.getStatus() != 1) {
            return 0;
        }

        List<DropParticipant> participants = participantMapper.selectList(
                new LambdaQueryWrapper<DropParticipant>().eq(DropParticipant::getDropId, dropId));
        if (participants.isEmpty()) {
            return 0;
        }

        // 先清空历史中签标记，避免重复开奖造成中签人数累加
        for (DropParticipant p : participants) {
            if (p.getIsWinner() != null && p.getIsWinner() == 1) {
                p.setIsWinner(0);
                participantMapper.updateById(p);
            }
        }

        List<DropParticipant> pool = new ArrayList<>(participants);
        Collections.shuffle(pool, new java.security.SecureRandom());

        int winnerCount = Math.min(
                drop.getTotalStock() == null ? 0 : drop.getTotalStock(), pool.size());
        for (int i = 0; i < winnerCount; i++) {
            DropParticipant p = pool.get(i);
            p.setIsWinner(1);
            participantMapper.updateById(p);
        }

        drop.setStatus(2);
        dropMapper.updateById(drop);

        // 清理 Redis 中的名额缓存，活动已结束
        try {
            redisTemplate.delete(STOCK_KEY + dropId);
            redisTemplate.delete(USERS_KEY + dropId);
        } catch (Exception e) {
            log.debug("清理发售缓存失败（可忽略）: dropId={}", dropId);
        }
        return winnerCount;
    }
    // ==================== 发布限量抽签（管理员 / 商家） ====================

    /**
     * 发布一场限量抽签。
     *
     * <p>限量发售的本质是"稀缺性营销"：名额远少于需求，
     * 用抽签决定购买资格。所以这里必须严格校验：
     * <ul>
     *   <li>名额不能超过商品库存（否则中签了发不出货）；</li>
     *   <li>抽签时间必须在报名结束之后（否则逻辑倒挂）；</li>
     *   <li>商品必须是在售状态。</li>
     * </ul>
     *
     * @param productId   抽签商品
     * @param title       活动标题
     * @param totalStock  限量名额
     * @param startHours  几小时后开始（0 = 立即开始）
     * @param durationHours 报名持续多少小时
     * @param drawDelayHours 报名结束后几小时开奖
     */
    @Transactional
    public Map<String, Object> createDrop(Long productId, String title, Integer totalStock,
                                          Integer startHours, Integer durationHours,
                                          Integer drawDelayHours) {
        if (productId == null) {
            throw new BizException(400, "请选择抽签商品");
        }
        if (title == null || title.trim().length() < 2) {
            throw new BizException(400, "活动标题至少 2 个字");
        }

        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(400, "商品不存在");
        }
        if (product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException(400, "该商品已下架，不能发起抽签");
        }

        int stock = product.getStock() == null ? 0 : product.getStock();
        if (stock <= 0) {
            throw new BizException(400, "该商品库存为 0，无法限量发售");
        }

        int qty = totalStock == null ? Math.min(10, stock) : totalStock;
        if (qty < 1) {
            throw new BizException(400, "限量名额至少 1 个");
        }
        if (qty > stock) {
            throw new BizException(400, "限量名额不能超过商品库存（当前库存 " + stock + " 件）");
        }

        int startH = startHours == null ? 0 : startHours;
        if (startH < 0 || startH > 24 * 30) {
            throw new BizException(400, "开始时间需在 0-720 小时之间");
        }
        int durH = durationHours == null ? 72 : durationHours;
        if (durH < 1 || durH > 24 * 30) {
            throw new BizException(400, "报名时长需在 1-720 小时之间");
        }
        int drawH = drawDelayHours == null ? 1 : drawDelayHours;
        if (drawH < 0 || drawH > 720) {
            throw new BizException(400, "开奖延迟需在 0-720 小时之间");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.plusHours(startH);
        LocalDateTime end = start.plusHours(durH);
        LocalDateTime draw = end.plusHours(drawH);

        Drop d = new Drop();
        d.setProductId(productId);
        d.setTitle(title.trim());
        // 0 未开始 / 1 进行中 / 2 已结束
        d.setStatus(startH == 0 ? 1 : 0);
        d.setStartTime(start);
        d.setEndTime(end);
        d.setDrawTime(draw);
        d.setTotalStock(qty);
        d.setParticipantCount(0);
        dropMapper.insert(d);

        // 名额预置到 Redis（立即开始的活动才需要，避免提前被抢）
        if (startH == 0) {
            try {
                initStock(d.getId());
            } catch (Exception e) {
                log.warn("初始化 Redis 名额失败，将在参与时实时计算 dropId={}", d.getId(), e);
            }
        }

        log.info("发布限量抽签 dropId={} productId={} qty={}", d.getId(), productId, qty);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "限量发售已发布");
        out.put("dropId", d.getId());
        return out;
    }

    /**
     * 结束一场抽签（管理员/商家手动关闭）
     */
    @Transactional
    public Map<String, Object> closeDrop(Long dropId) {
        Drop d = dropMapper.selectById(dropId);
        if (d == null) {
            throw new BizException(404, "活动不存在");
        }
        dropMapper.update(null, new LambdaUpdateWrapper<Drop>()
                .eq(Drop::getId, dropId)
                .set(Drop::getStatus, 2));
        return Map.of("success", true, "message", "活动已结束");
    }

    /**
     * 管理端：全部抽签（含未开始/已结束）
     */
    public List<Map<String, Object>> adminList() {
        List<Drop> rows = dropMapper.selectList(new LambdaQueryWrapper<Drop>()
                .orderByDesc(Drop::getCreatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Drop d : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("productId", d.getProductId());
            m.put("title", d.getTitle());
            m.put("status", d.getStatus());
            m.put("startTime", d.getStartTime());
            m.put("endTime", d.getEndTime());
            m.put("drawTime", d.getDrawTime());
            m.put("totalStock", d.getTotalStock());
            m.put("participantCount", d.getParticipantCount());
            m.put("remain", remainStock(d));
            Product p = productMapper.selectById(d.getProductId());
            if (p != null) {
                m.put("productName", p.getName());
                m.put("productImage", p.getImage());
                m.put("productPrice", p.getPrice());
            }
            // 是否已到开奖时间但还没开奖
            boolean canDraw = d.getDrawTime() != null
                    && d.getDrawTime().isBefore(LocalDateTime.now())
                    && d.getStatus() != null && d.getStatus() != 2;
            m.put("canDraw", canDraw);
            out.add(m);
        }
        return out;
    }

    /**
     * 可发起抽签的商品（有库存且在售）
     */
    public List<Product> droppableProducts() {
        return productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .gt(Product::getStock, 0)
                .orderByDesc(Product::getSales));
    }
    // ==================== 中签公示 ====================

    /**
     * 抽签结果公示。
     *
     * <p>开奖后所有人都能看到哪些人中签——这是抽签的"公信力"所在。
     * 隐含两个规则：
     * <ul>
     *   <li>未开奖时只显示"将于 xx 开奖"，不泄露名单；</li>
     *   <li>中签用户昵称做脱敏处理（保留首尾），保护隐私但可自证。</li>
     * </ul>
     */
    public Map<String, Object> result(Long dropId, Long currentUserId) {
        Drop drop = dropMapper.selectById(dropId);
        if (drop == null) {
            throw new BizException(404, "活动不存在");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dropId", dropId);
        out.put("title", drop.getTitle());
        out.put("status", drop.getStatus());
        out.put("drawTime", drop.getDrawTime());
        out.put("totalStock", drop.getTotalStock());

        Product product = productMapper.selectById(drop.getProductId());
        if (product != null) {
            out.put("productName", product.getName());
            out.put("productImage", product.getImage());
        }

        List<DropParticipant> all = participantMapper.selectList(
                new LambdaQueryWrapper<DropParticipant>().eq(DropParticipant::getDropId, dropId));
        out.put("participantCount", all.size());

        // 已开奖才公布名单
        boolean drawn = drop.getStatus() != null && drop.getStatus() == 2;
        out.put("drawn", drawn);

        if (!drawn) {
            // 未开奖：只给倒计时信息
            out.put("winners", new ArrayList<>());
            out.put("currentUserWinner", false);
            out.put("currentUserJoined", all.stream()
                    .anyMatch(p -> Objects.equals(p.getUserId(), currentUserId)));
            return out;
        }

        List<Map<String, Object>> winners = new ArrayList<>();
        boolean meWin = false;
        boolean meJoined = false;

        for (DropParticipant p : all) {
            if (Objects.equals(p.getUserId(), currentUserId)) {
                meJoined = true;
                if (p.getIsWinner() != null && p.getIsWinner() == 1) {
                    meWin = true;
                }
            }
            if (p.getIsWinner() == null || p.getIsWinner() != 1) {
                continue;
            }
            Map<String, Object> w = new LinkedHashMap<>();
            w.put("userId", p.getUserId());
            w.put("nickname", maskName(p.getUserId()));
            winners.add(w);
        }

        out.put("winners", winners);
        out.put("winnerCount", winners.size());
        out.put("currentUserWinner", meWin);
        out.put("currentUserJoined", meJoined);
        return out;
    }

    /**
     * 昵称脱敏：保留首字和末字，中间用 * 代替。
     * 例如 "小张三" -> "小*三"，既保护隐私又能让本人认出来。
     */
    private String maskName(Long userId) {
        if (userId == null) {
            return "匿名用户";
        }
        User u = userMapper.selectById(userId);
        String name = u == null ? null
                : (u.getNickname() != null && !u.getNickname().isEmpty()
                    ? u.getNickname() : u.getUsername());
        if (name == null || name.isEmpty()) {
            return "用户" + userId;
        }
        if (name.length() <= 1) {
            return name + "*";
        }
        if (name.length() == 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }
}