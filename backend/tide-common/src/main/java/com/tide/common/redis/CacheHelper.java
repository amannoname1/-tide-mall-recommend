package com.tide.common.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * 缓存工具：集中处理缓存三大经典问题，并保证 Redis 故障时业务不中断。
 *
 * <ul>
 *   <li><b>缓存穿透</b>：查询不存在的数据时缓存空值（短 TTL），避免每次都打到数据库。</li>
 *   <li><b>缓存雪崩</b>：TTL 加随机抖动，避免大批 key 同时失效造成数据库瞬时峰值。</li>
 *   <li><b>缓存击穿</b>：热点 key 失效瞬间用互斥锁，只放一个线程回源，其余线程短暂等待。</li>
 * </ul>
 *
 * 全部方法都做了异常兜底：Redis 不可用时直接回源数据库，保证商城主流程可用。
 */
@Slf4j
@Component
public class CacheHelper {

    /** 空值占位符：命中它表示"该数据确实不存在"，用于防穿透 */
    private static final String NULL_HOLDER = "__NULL__";

    private final RedisTemplate<String, Object> redisTemplate;

    public CacheHelper(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 带缓存的查询（含防穿透、防雪崩、防击穿）
     *
     * @param key      缓存 key
     * @param ttl      基础过期时间
     * @param loader   回源逻辑
     */
    @SuppressWarnings("unchecked")
    public <T> T getWithCache(String key, Duration ttl, Supplier<T> loader) {
        // 1) 先查缓存
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (NULL_HOLDER.equals(cached)) {
                return null; // 防穿透：命中的是空值占位
            }
            if (cached != null) {
                log.debug("缓存命中：key={}", key);
                return (T) cached;
            }
        } catch (Exception e) {
            // 反序列化失败等异常不应影响业务，直接回源
            log.warn("Redis 读取失败，直接回源：key={}, err={}", key, e.getMessage());
            return loader.get();
        }

        // 2) 缓存未命中，用互斥锁防击穿
        String lockKey = "lock:" + key;
        boolean locked = false;
        try {
            locked = Boolean.TRUE.equals(
                    redisTemplate.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10)));
            if (!locked) {
                // 没抢到锁：短暂等待后重试一次缓存，避免大量线程同时回源
                Thread.sleep(60);
                Object retry = redisTemplate.opsForValue().get(key);
                if (retry != null && !NULL_HOLDER.equals(retry)) {
                    return (T) retry;
                }
                // 仍未命中则本线程也回源，保证不无限等待
                return loader.get();
            }
        } catch (Exception e) {
            log.warn("Redis 加锁失败，直接回源：key={}, err={}", key, e.getMessage());
            return loader.get();
        }

        try {
            T value = loader.get();
            try {
                // 3) 写缓存：空值也缓存（防穿透），TTL 加随机抖动（防雪崩）
                Duration realTtl = jitter(ttl);
                if (value == null) {
                    redisTemplate.opsForValue().set(key, NULL_HOLDER, Duration.ofSeconds(60));
                } else {
                    redisTemplate.opsForValue().set(key, value, realTtl);
                }
            } catch (Exception e) {
                log.warn("Redis 写入失败，忽略：key={}, err={}", key, e.getMessage());
            }
            return value;
        } finally {
            if (locked) {
                try {
                    redisTemplate.delete(lockKey);
                } catch (Exception e) {
                    log.debug("释放锁失败：key={}", lockKey);
                }
            }
        }
    }

    /**
     * 主动删除缓存（数据变更时调用，保证一致性）
     */
    public void evict(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("缓存删除失败：key={}, err={}", key, e.getMessage());
        }
    }

    /**
     * 按前缀批量删除（用于推荐结果整体失效）
     */
    public void evictByPrefix(String prefix) {
        try {
            var keys = redisTemplate.keys(prefix + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("按前缀删除缓存失败：prefix={}, err={}", prefix, e.getMessage());
        }
    }

    public boolean setIfAbsent(String key, String value, Duration ttl) {
        try {
            return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, value, ttl));
        } catch (Exception e) {
            log.warn("setIfAbsent 失败：key={}, err={}", key, e.getMessage());
            return false;
        }
    }

    public boolean isAvailable() {
        try {
            redisTemplate.hasKey("__health__");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * TTL 随机抖动 ±20%，避免缓存雪崩
     */
    private Duration jitter(Duration base) {
        long ms = base.toMillis();
        long delta = (long) (ms * 0.2);
        long result = ms + ThreadLocalRandom.current().nextLong(-delta, delta + 1);
        return Duration.ofMillis(Math.max(1000, result));
    }
}