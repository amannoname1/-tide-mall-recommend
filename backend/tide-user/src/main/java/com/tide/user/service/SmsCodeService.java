package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.user.mapper.UserMapper;
import com.tide.user.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 短信验证码登录服务。
 *
 * <h3>安全设计（这些是答辩时最容易被问到的点）</h3>
 * <ol>
 *   <li><b>验证码存储</b>：存 Redis 而非数据库，天然带 TTL，过期自动清理；</li>
 *   <li><b>有效期 5 分钟</b>，且<b>一次性</b>——校验成功立即删除，防止重放；</li>
 *   <li><b>错误次数限制</b>：同一手机号最多试 5 次，超过即作废该验证码，
 *       防止暴力枚举（6 位数字只有 100 万种，不限次数是可被穷举的）；</li>
 *   <li><b>发送频率限制</b>：同一手机号 60 秒内只能发一次，
 *       防止短信轰炸和接口被刷造成费用损失；</li>
 *   <li><b>每日上限</b>：同一手机号每天最多 10 条，进一步控制成本；</li>
 *   <li><b>手机号格式校验</b>：正则拦截明显非法的号码。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsCodeService {

    private final StringRedisTemplate redisTemplate;
    private final UserMapper userMapper;
    private final SmsSender smsSender;
    private final JwtUtil jwtUtil;

    /** 验证码有效期 */
    @Value("${sms.code-ttl-seconds:300}")
    private long codeTtlSeconds;

    /** 发送间隔（秒） */
    @Value("${sms.resend-interval-seconds:60}")
    private long resendInterval;

    /** 每日发送上限 */
    @Value("${sms.daily-limit:10}")
    private long dailyLimit;

    /** 最大校验尝试次数 */
    @Value("${sms.max-verify-attempts:5}")
    private int maxVerifyAttempts;

    /** 中国大陆手机号 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private static final String KEY_CODE = "sms:login:code:";
    private static final String KEY_ATTEMPT = "sms:login:attempt:";
    private static final String KEY_RESEND = "sms:login:resend:";
    private static final String KEY_DAILY = "sms:login:daily:";

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 发送登录验证码
     *
     * @return 结果信息；本地模拟模式下会附带 devCode 供演示
     */
    public Map<String, Object> sendCode(String phone) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new BizException(400, "请输入正确的手机号");
        }
        String p = phone.trim();

        // 手机号必须已注册，否则验证码登录无法定位账号
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getPhone, p));
        if (user == null) {
            throw new BizException(400, "该手机号未注册，请先注册账号");
        }

        // 频率限制：60 秒内不可重复发送
        String resendKey = KEY_RESEND + p;
        Boolean first = redisTemplate.opsForValue().setIfAbsent(resendKey, "1", Duration.ofSeconds(resendInterval));
        if (!Boolean.TRUE.equals(first)) {
            Long ttl = redisTemplate.getExpire(resendKey);
            throw new BizException(429, "发送过于频繁，请 " + Math.max(ttl == null ? resendInterval : ttl, 1) + " 秒后再试");
        }

        // 每日上限
        String dailyKey = KEY_DAILY + p;
        Long sent = redisTemplate.opsForValue().increment(dailyKey);
        if (sent != null && sent == 1L) {
            redisTemplate.expire(dailyKey, Duration.ofDays(1));
        }
        if (sent != null && sent > dailyLimit) {
            throw new BizException(429, "该手机号今日发送次数已达上限");
        }

        // 生成 6 位验证码
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));

        // 发送
        Map<String, Object> sendResult = smsSender.sendLoginCode(p, code);
        boolean sentOk = Boolean.TRUE.equals(sendResult.get("success"));
        if (!sentOk) {
            // 发送失败：回滚频率限制，让用户可以立即重试
            redisTemplate.delete(resendKey);
            // 把真实原因带回前端，避免只看到"发送失败"却不知为何
            Object reason = sendResult.get("response") != null
                    ? sendResult.get("response") : sendResult.get("error");
            String hint = reason == null ? "" : "（" + reason + "）";
            throw new BizException(500, "短信发送失败" + hint);
        }

        // 存码 + 重置尝试次数
        redisTemplate.opsForValue().set(KEY_CODE + p, code, Duration.ofSeconds(codeTtlSeconds));
        redisTemplate.delete(KEY_ATTEMPT + p);

        result.put("success", true);
        result.put("message", "验证码已发送，5 分钟内有效");
        result.put("expireSeconds", codeTtlSeconds);
        result.put("channel", sendResult.get("channel"));
        // 仅在本地模拟通道下把验证码回传，方便演示；真实通道绝不返回
        if (!smsSender.isRealChannel()) {
            result.put("devCode", code);
            result.put("devNotice", "未配置真实短信通道，验证码已输出到后端日志（演示用）");
        }
        log.info("登录验证码已下发 phone={} channel={}", maskPhone(p), sendResult.get("channel"));
        return result;
    }

    /**
     * 验证码登录：校验通过后签发 token
     */
    public Map<String, Object> loginByCode(String phone, String code) {
        if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new BizException(400, "请输入正确的手机号");
        }
        if (!StringUtils.hasText(code)) {
            throw new BizException(400, "请输入验证码");
        }
        String p = phone.trim();

        String codeKey = KEY_CODE + p;
        String saved = redisTemplate.opsForValue().get(codeKey);
        if (saved == null) {
            throw new BizException(400, "验证码已过期或未发送，请重新获取");
        }

        // 尝试次数限制：防止暴力枚举 6 位数字
        String attemptKey = KEY_ATTEMPT + p;
        Long attempts = redisTemplate.opsForValue().increment(attemptKey);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(attemptKey, Duration.ofSeconds(codeTtlSeconds));
        }
        if (attempts != null && attempts > maxVerifyAttempts) {
            // 超限直接作废，强制重新获取
            redisTemplate.delete(codeKey);
            redisTemplate.delete(attemptKey);
            throw new BizException(400, "验证码错误次数过多，已失效，请重新获取");
        }

        if (!saved.equals(code.trim())) {
            long left = Math.max(maxVerifyAttempts - (attempts == null ? 0 : attempts), 0);
            throw new BizException(400, "验证码错误，还可尝试 " + left + " 次");
        }

        // 校验成功：立刻删除，保证一次性使用
        redisTemplate.delete(codeKey);
        redisTemplate.delete(attemptKey);

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, p));
        if (user == null) {
            throw new BizException(400, "该手机号未注册");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        user.setPassword(null);

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}