package com.tide.user.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 短信发送服务。
 *
 * <h3>双通道设计</h3>
 * <ul>
 *   <li><b>真实通道</b>：按阿里云短信服务（Dysmsapi）的 RPC 签名规范实现，
 *       配置了 AccessKey 后即走真实短信；</li>
 *   <li><b>本地模拟通道</b>：未配置 AccessKey 时自动降级，
 *       验证码打印到日志并在接口响应里回传（仅开发/演示用）。
 *       这样答辩现场不依赖短信服务商也能完整演示。</li>
 * </ul>
 *
 * <h3>为什么自己实现签名而不是引 SDK</h3>
 * 阿里云短信 SDK 依赖较多、版本升级频繁，而这里的调用非常单一（一个 SendSms 接口）。
 * 按官方 RPC 签名规则手写可以避免引入一堆传递依赖，
 * 也便于在论文里说明"我们理解其鉴权机制"。
 *
 * <p>签名算法要点：把公共参数与业务参数按 key 字典序排列，
 * 拼成规范化查询串后做 {@code HMAC-SHA1}，再 Base64 编码。
 */
@Slf4j
@Service
public class SmsSender {

    @Value("${sms.enabled:false}")
    private boolean enabled;

    @Value("${sms.access-key-id:}")
    private String accessKeyId;

    @Value("${sms.access-key-secret:}")
    private String accessKeySecret;

    @Value("${sms.sign-name:TIDE潮牌}")
    private String signName;

    @Value("${sms.template-code:}")
    private String templateCode;

    /** 验证码在模板中的变量名，如 ${code} 中的 code */
    @Value("${sms.template-param-name:code}")
    private String templateParamName;

    @Value("${sms.endpoint:https://dysmsapi.aliyuncs.com}")
    private String endpoint;

    private static final String API_VERSION = "2017-05-25";
    private static final String ACTION = "SendSms";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @PostConstruct
    public void init() {
        if (enabled && org.springframework.util.StringUtils.hasText(accessKeyId)
                && org.springframework.util.StringUtils.hasText(accessKeySecret)
                && org.springframework.util.StringUtils.hasText(templateCode)) {
            log.info("短信通道已启用：阿里云 Dysmsapi，签名={}，模板={}", signName, templateCode);
        } else {
            log.warn("短信通道未配置完整，已降级为【本地模拟】——验证码将输出到日志与接口响应。"
                    + "配置 SMS_ENABLED=true 及 AccessKey/模板后可切真实短信。");
        }
    }

    /**
     * 短信通道是否走真实服务商
     */
    public boolean isRealChannel() {
        return enabled
                && org.springframework.util.StringUtils.hasText(accessKeyId)
                && org.springframework.util.StringUtils.hasText(accessKeySecret)
                && org.springframework.util.StringUtils.hasText(templateCode);
    }

    /**
     * 发送登录验证码。
     *
     * @param phone 手机号
     * @param code  验证码（6 位数字）
     * @return 发送结果，含 channel（real/mock）
     */
    public Map<String, Object> sendLoginCode(String phone, String code) {
        if (!isRealChannel()) {
            log.info("【本地模拟短信】手机号={} 验证码={}（未配置真实短信通道）", phone, code);
            return Map.of("channel", "mock", "success", true);
        }

        try {
            String body = doAliyunSend(phone, code);
            // 阿里云成功返回 {"Code":"OK",...}；失败会有 Message/Code 字段
            boolean ok = body != null && body.contains("\"Code\":\"OK\"");
            if (ok) {
                log.info("短信已发送：phone={}", maskPhone(phone));
                return Map.of("channel", "real", "success", true);
            }
            // 把阿里云返回的错误信息提取出来，便于定位（签名未审核/欠费/限流等）
            String reason = extractReason(body);
            log.warn("短信发送失败 phone={} 原因={} 原始响应={}", maskPhone(phone), reason, body);
            return Map.of("channel", "real", "success", false, "response", reason);
        } catch (Exception e) {
            log.error("短信发送异常 phone={}", maskPhone(phone), e);
            return Map.of("channel", "real", "success", false, "error", e.getMessage());
        }
    }

    /**
     * 从阿里云错误响应里提取可读原因。
     *
     * <p>常见错误码：
     * <ul>
     *   <li>{@code isv.SMS_SIGNATURE_ILLEGAL} —— 签名未审核通过或不存在</li>
     *   <li>{@code isv.SMS_TEMPLATE_ILLEGAL} —— 模板未审核通过</li>
     *   <li>{@code isv.BUSINESS_LIMIT_CONTROL} —— 发送频率超限</li>
     *   <li>{@code isv.AMOUNT_NOT_ENOUGH} —— 账户余额不足</li>
     * </ul>
     */
    private String extractReason(String body) {
        if (body == null) {
            return "无响应";
        }
        String msg = match(body, "\"Message\"\\s*:\\s*\"([^\"]*)\"");
        String code = match(body, "\"Code\"\\s*:\\s*\"([^\"]*)\"");
        if (msg != null && code != null) {
            return code + ": " + msg;
        }
        return code != null ? code : msg;
    }

    private String match(String text, String regex) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 调用阿里云 SendSms。
     *
     * <p>注意：验证码必须放在 TemplateParam 里（如 {"code":"123456"}），
     * 不能拼进 SignName —— 平台规定短信正文由【签名】+【模板】组成，
     * 把动态验证码写进签名会导致审核失败。
     */
    private String doAliyunSend(String phone, String code) throws Exception {
        TreeMap<String, String> params = new TreeMap<>();
        params.put("AccessKeyId", accessKeyId);
        params.put("Action", ACTION);
        params.put("Format", "JSON");
        params.put("RegionId", "cn-hangzhou");
        params.put("SignatureMethod", "HMAC-SHA1");
        params.put("SignatureNonce", UUID.randomUUID().toString());
        params.put("SignatureVersion", "1.0");
        params.put("Timestamp", ZonedDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")));
        params.put("Version", API_VERSION);
        // 业务参数
        params.put("PhoneNumbers", phone);
        params.put("SignName", signName);
        params.put("TemplateCode", templateCode);
        params.put("TemplateParam", "{\"" + templateParamName + "\":\"" + code + "\"}");

        // ---- 构造待签名字符串 ----
        StringBuilder canonical = new StringBuilder();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (canonical.length() > 0) {
                canonical.append('&');
            }
            canonical.append(percentEncode(e.getKey()))
                    .append('=')
                    .append(percentEncode(e.getValue()));
        }
        // 注意：Dysmsapi 只接受 POST。
        // 用 GET 会返回 UnsupportedHTTPMethod，
        // 且签名串里的 HTTPMethod 必须与真实请求方法一致，否则 SignatureDoesNotMatch。
        String stringToSign = "POST&" + percentEncode("/") + "&" + percentEncode(canonical.toString());

        // ---- HMAC-SHA1 签名 ----
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec((accessKeySecret + "&").getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        String signature = Base64.getEncoder()
                .encodeToString(mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8)));

        String url = endpoint + "/?Signature=" + percentEncode(signature) + "&" + canonical;

        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("User-Agent", "TIDE-Mall/1.0")
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        return resp.body();
    }

    /**
     * 阿里云要求的百分号编码：空格→%20、*→%2A、~不编码
     */
    private String percentEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }

    /**
     * 手机号脱敏，避免日志泄露
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}