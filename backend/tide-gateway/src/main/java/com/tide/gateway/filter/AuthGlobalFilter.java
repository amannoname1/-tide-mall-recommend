package com.tide.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 全局鉴权过滤器：白名单放行，其余校验 JWT，并透传用户ID
 */
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    /**
     * 与 tide-user 的 JwtUtil 保持一致的密钥，可通过配置/环境变量覆盖，
     * 避免密钥硬编码在源码中（生产环境务必用 JWT_SECRET 覆盖）。
     */
    private final SecretKey key;

    public AuthGlobalFilter(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** 认证接口（登录/注册/短信验证码），POST 请求也必须无条件放行 */
    private static final List<String> AUTH_WHITE_LIST = List.of(
            "/api/user/login",
            "/api/user/register",
            // 验证码登录：发送验证码与凭码登录都必须允许匿名访问，
            // 否则用户还没登录就被 401 拦住，根本无法获取验证码。
            "/api/user/sms/send",
            "/api/user/sms/login"
    );

    /** 无需登录即可访问的只读路径（仅对 GET 请求放行） */
    private static final List<String> WHITE_LIST = List.of(
            "/api/product/list",
            "/api/product/hot",
            "/api/product/brands",
            "/api/product/style/**",
            "/api/product/ids",
            // 商品详情：未登录也应能浏览单品页与相似推荐
            "/api/product/*",
            // 限量发售列表与剩余名额：属于营销展示内容，未登录可看
            "/api/drop/list",
            "/api/drop/remain/*",
            // 鉴定验真是公开能力：买家拿到实物后无需登录即可查真伪
            "/api/cert/verify",
            "/api/cert/summary",
            "/api/cert/list",
            // 盘口与价格走势属于行情信息，公开可看
            "/api/trade/market",
            "/api/trade/price-trend",
            // 商品评价列表与评分汇总：未登录也应能参考别人的评价
            "/api/review/list",
            "/api/review/summary",
            // 物流时间轴：只读查询
            "/api/logistics/timeline",
            // 领券中心：未登录也能浏览有哪些券可领
            "/api/coupon/center",
            // 社区动态流与详情：未登录也能逛社区
            "/api/post/feed",
            "/api/post/feed/product/*",
            "/api/post/detail/*",
            // 商品尺码表：选尺码前先看规格，公开即可
            "/api/size/chart",
            // 上架表单下拉选项：只是枚举值，公开无妨
            "/api/listing/options",
            // 店铺浏览：未登录也能看店铺和店内商品
            "/api/shop/list",
            "/api/shop/*",
            "/api/shop/by-product/*",
            // 抽签公示：所有人都能看到中签名单
            "/api/drop/result/*",
            // 企业列表/详情：公开展示
            "/api/enterprise/list",
            "/api/enterprise/stats-placeholder",
            "/api/size/recommend",
            "/api/recommend/home",
            "/api/recommend/hot",
            "/api/recommend/style",
            "/api/recommend/similar",
            // AI 商品召回只读接口，供未登录用户预览推荐结果
            "/api/ai/retrieve"
    );

    /** 需要管理员角色（role=1）才能访问的路径 */
    private static final List<String> ADMIN_LIST = List.of(
            "/api/admin/**",
            "/api/product/save",
            "/api/drop/draw/**",
            // 批量签发鉴定证书属于后台操作
            "/api/cert/issue-all",
            "/api/cert/issue",
            // 经营数据：销售趋势、风格分布、热销榜、看板
            // 这些是内部经营指标，普通用户不应看到
            "/api/stats/**",
            // 开店申请审批：只有管理员能批
            "/api/shop-apply/admin/**",
            // 管理员：发布平台券与管理抽签
            "/api/merchant/admin/**",
            "/api/drop/admin/**"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        // 商品写接口（新增/修改/删除）必须由管理员操作，避免匿名用户改动商品与库存
        boolean productWrite = path.startsWith("/api/product/")
                && !method.equals("GET");
        boolean needAdmin = productWrite
                || ADMIN_LIST.stream().anyMatch(pattern -> MATCHER.match(pattern, path));

        // 认证接口（登录/注册）无条件放行，不限制请求方法（登录是 POST）
        if (AUTH_WHITE_LIST.stream().anyMatch(pattern -> MATCHER.match(pattern, path))) {
            return chain.filter(exchange);
        }

        // 其余只读白名单仅对 GET 放行，防止写操作借道白名单
        if (!needAdmin && method.equals("GET")
                && WHITE_LIST.stream().anyMatch(pattern -> MATCHER.match(pattern, path))) {
            return chain.filter(exchange);
        }

        // 校验 JWT
        String auth = request.getHeaders().getFirst("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(auth.substring(7))
                    .getBody();

            // 管理员接口校验角色，防止普通用户越权
            if (needAdmin && !isAdmin(claims)) {
                exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                return exchange.getResponse().setComplete();
            }

            // 将用户信息透传下游服务；先移除外部伪造的同名头，防止越权
            ServerHttpRequest mutated = request.mutate()
                    .headers(headers -> {
                        headers.remove("X-User-Id");
                        headers.remove("X-Username");
                        headers.remove("X-User-Role");
                    })
                    .header("X-User-Id", claims.getSubject())
                    .header("X-Username", String.valueOf(claims.get("username")))
                    .header("X-User-Role", String.valueOf(claims.get("role")))
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception e) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    private boolean isAdmin(Claims claims) {
        Object role = claims.get("role");
        if (role instanceof Number number) {
            return number.intValue() == 1;
        }
        return "1".equals(String.valueOf(role));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
