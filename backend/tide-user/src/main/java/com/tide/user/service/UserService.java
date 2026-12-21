package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.user.mapper.UserMapper;
import com.tide.user.util.JwtUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户服务
 */
@Service
public class UserService extends ServiceImpl<UserMapper, User> {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtUtil jwtUtil;

    public UserService(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * 注册
     */
    public void register(String username, String password, String nickname, String styleTags) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new BizException(400, "用户名和密码不能为空");
        }
        Long count = baseMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (count > 0) {
            throw new BizException(400, "用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(encoder.encode(password));
        user.setNickname(StringUtils.hasText(nickname) ? nickname : username);
        user.setStyleTags(styleTags);
        user.setRole(0);
        baseMapper.insert(user);
    }

    /**
     * 登录，返回 token + 用户信息
     */
    public Map<String, Object> login(String username, String password) {
        User user = baseMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null || !encoder.matches(password, user.getPassword())) {
            throw new BizException(400, "用户名或密码错误");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", safeUser(user));
        return result;
    }

    /**
     * 根据 token 获取用户信息
     */
    public User getByToken(String token) {
        Long userId = jwtUtil.getUserId(token);
        return safeUser(baseMapper.selectById(userId));
    }

    /**
     * 更新偏好风格标签
     */
    public void updateStyleTags(Long userId, String styleTags) {
        User user = baseMapper.selectById(userId);
        if (user == null) {
            throw new BizException(400, "用户不存在");
        }
        user.setStyleTags(styleTags);
        baseMapper.updateById(user);
    }

    /**
     * 更新身体数据（尺码助手用）。
     *
     * <p>做基本合理性校验：身高 120-230cm、体重 30-200kg，
     * 否则脏数据会直接污染尺码推荐结果。
     */
    public void updateBody(Long userId, Integer height, Integer weight, String bodyType) {
        User user = baseMapper.selectById(userId);
        if (user == null) {
            throw new BizException(400, "用户不存在");
        }
        if (height != null && (height < 120 || height > 230)) {
            throw new BizException(400, "身高需在 120-230cm 之间");
        }
        if (weight != null && (weight < 30 || weight > 200)) {
            throw new BizException(400, "体重需在 30-200kg 之间");
        }
        user.setHeight(height);
        user.setWeight(weight);
        user.setBodyType(bodyType);
        baseMapper.updateById(user);
    }

    /**
     * 账户余额
     */
    public java.math.BigDecimal getBalance(Long userId) {
        User user = baseMapper.selectById(userId);
        if (user == null) {
            throw new BizException(400, "用户不存在");
        }
        return user.getBalance();
    }

    /**
     * 模拟充值
     */
    public java.math.BigDecimal recharge(Long userId, java.math.BigDecimal amount) {
        if (amount == null || amount.compareTo(java.math.BigDecimal.ZERO) <= 0
                || amount.compareTo(new java.math.BigDecimal("100000")) > 0) {
            throw new BizException(400, "充值金额需在 0.01~100000 之间");
        }
        User user = baseMapper.selectById(userId);
        if (user == null) {
            throw new BizException(400, "用户不存在");
        }
        java.math.BigDecimal balance = user.getBalance() == null
                ? java.math.BigDecimal.ZERO : user.getBalance();
        user.setBalance(balance.add(amount));
        baseMapper.updateById(user);
        return user.getBalance();
    }

    /**
     * 脱敏：去除密码
     */
    private User safeUser(User user) {
        if (user != null) {
            user.setPassword(null);
        }
        return user;
    }
}
