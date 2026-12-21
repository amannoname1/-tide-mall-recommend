package com.tide.common.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 统一配置。
 *
 * <h3>为什么不用默认序列化器</h3>
 * 默认的 {@code JdkSerializationRedisSerializer} 产生不可读的二进制内容，
 * 且要求实体实现 Serializable，排障时无法用 redis-cli 直接看内容。
 * 这里改为 String key + JSON value。
 *
 * <h3>关于类型信息（本处踩过的坑）</h3>
 * 缓存的值是 {@code List<RecommendItem>} 这类泛型集合。JDK 泛型擦除后，
 * 反序列化到 {@code Object} 时若不携带类型信息，只会得到 LinkedHashMap，
 * 导致后续强转失败。因此必须开启 default typing。
 * <p>
 * 但 typing 模式选择很关键：用 {@code NON_FINAL} 时，Jackson 会给
 * ArrayList 这类非 final 类型也写入类型 id，而顶层对象按 Object 读取时
 * 会报 <em>"Unexpected token (START_ARRAY), expected VALUE_STRING"</em>，
 * 表现为**缓存能写进去却永远读不出来**（静默退化为每次查库，缓存形同虚设）。
 * 改用 {@code EVERYTHING} 可让顶层数组/集合同样携带类型信息，读写一致。
 */
@Configuration
public class RedisConfig {

    /**
     * 构建供 Redis 使用的 ObjectMapper。
     */
    private ObjectMapper buildMapper() {
        ObjectMapper mapper = new ObjectMapper();

        // 支持实体中的 LocalDateTime 字段
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // 允许访问私有字段（实体均为 private + Lombok getter/setter）
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);

        // 忽略反序列化时出现的未知字段，避免实体新增字段导致老缓存读取失败
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        // 关键：EVERYTHING 保证顶层集合/数组也带类型信息，读写对称
        mapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.EVERYTHING,
                JsonTypeInfo.As.PROPERTY);

        return mapper;
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        ObjectMapper mapper = buildMapper();
        GenericJackson2JsonRedisSerializer json = new GenericJackson2JsonRedisSerializer(mapper);
        StringRedisSerializer str = new StringRedisSerializer();

        template.setKeySerializer(str);
        template.setHashKeySerializer(str);
        template.setValueSerializer(json);
        template.setHashValueSerializer(json);
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory factory) {
        return new StringRedisTemplate(factory);
    }
}