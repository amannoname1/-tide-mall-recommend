package com.tide.user.controller;

import com.tide.common.entity.User;
import com.tide.common.result.Result;
import com.tide.user.service.SmsCodeService;
import com.tide.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户接口
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final SmsCodeService smsCodeService;

    public UserController(UserService userService, SmsCodeService smsCodeService) {
        this.userService = userService;
        this.smsCodeService = smsCodeService;
    }

    @PostMapping("/register")
    public Result<Void> register(@RequestBody Map<String, String> body) {
        userService.register(body.get("username"), body.get("password"),
                body.get("nickname"), body.get("styleTags"));
        return Result.success();
    }

    /**
     * 账号密码登录（保留原方式）
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return Result.success(userService.login(body.get("username"), body.get("password")));
    }

    /**
     * 发送登录短信验证码
     */
    @PostMapping("/sms/send")
    public Result<Map<String, Object>> sendSmsCode(@RequestBody Map<String, String> body) {
        return Result.success(smsCodeService.sendCode(body.get("phone")));
    }

    /**
     * 短信验证码登录
     */
    @PostMapping("/sms/login")
    public Result<Map<String, Object>> smsLogin(@RequestBody Map<String, String> body) {
        return Result.success(smsCodeService.loginByCode(body.get("phone"), body.get("code")));
    }

    @GetMapping("/info")
    public Result<User> info(HttpServletRequest request) {
        return Result.success(userService.getByToken(getToken(request)));
    }

    @PutMapping("/preference")
    public Result<Void> updatePreference(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = userService.getByToken(getToken(request)).getId();
        userService.updateStyleTags(userId, body.get("styleTags"));
        return Result.success();
    }

    /**
     * 更新身体数据（供尺码助手使用）
     */
    @PutMapping("/body")
    public Result<Void> updateBody(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Long userId = userService.getByToken(getToken(request)).getId();
        Integer height = body.get("height") == null ? null : Integer.valueOf(body.get("height").toString());
        Integer weight = body.get("weight") == null ? null : Integer.valueOf(body.get("weight").toString());
        String bodyType = body.get("bodyType") == null ? null : body.get("bodyType").toString();
        userService.updateBody(userId, height, weight, bodyType);
        return Result.success();
    }

    @GetMapping("/balance")
    public Result<java.math.BigDecimal> balance(HttpServletRequest request) {
        Long userId = userService.getByToken(getToken(request)).getId();
        return Result.success(userService.getBalance(userId));
    }

    @PostMapping("/recharge")
    public Result<java.math.BigDecimal> recharge(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Long userId = userService.getByToken(getToken(request)).getId();
        java.math.BigDecimal amount = new java.math.BigDecimal(body.get("amount").toString());
        return Result.success(userService.recharge(userId, amount));
    }

    private String getToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7);
        }
        throw new com.tide.common.exception.BizException(401, "未登录");
    }
}
