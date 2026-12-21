package com.tide.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.user.entity.AiChat;
import com.tide.user.mapper.AiChatMapper;
import com.tide.user.mapper.AiProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 穿搭助手服务。
 * <p>
 * 核心设计 —— RAG（检索增强生成）：
 * 大模型不掌握本平台的实时库存，若直接让它推荐，会出现"推荐了平台上根本买不到的商品"
 * 这类幻觉（原实现就硬编码了李宁/Supreme 等平台并不存在的品牌）。
 * 因此这里先从 t_product 真实库存中召回候选商品，把候选集作为事实依据注入 Prompt，
 * 强制模型只能从候选集中挑选，从而保证推荐结果"点得进去、买得到"。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

    private final AiChatMapper aiChatMapper;
    private final AiProductMapper productMapper;

    @Value("${deepseek.api-key:}")
    private String apiKey;

    @Value("${deepseek.endpoint:https://api.deepseek.com/chat/completions}")
    private String endpoint;

    @Value("${deepseek.model:deepseek-chat}")
    private String model;

    @Value("${deepseek.timeout-ms:20000}")
    private int timeoutMs;

    /** 候选商品数量上限，控制 Prompt 长度与 token 成本 */
    private static final int CANDIDATE_LIMIT = 12;

    /** 平台已知风格标签 */
    private static final List<String> KNOWN_STYLES =
            List.of("国潮", "街头", "机能", "日系", "复古", "未来感", "极简");

    private static final Pattern PRICE_PATTERN =
            Pattern.compile("(\\d{2,5})\\s*(?:元|块|以内|以下|左右|预算)?");

    /**
     * 系统提示词：明确要求"只能基于候选商品回答"，抑制幻觉
     */
    private static final String SYSTEM_PROMPT = """
            你是 TIDE 潮牌商城的 AI 穿搭助手，服务对象是喜欢国潮、街头、机能、日系、复古、未来感、极简风格的年轻人。

            【最重要规则】
            1. 你只能推荐【候选商品】列表里真实存在的商品，绝对不可以编造商品名、品牌或价格。
            2. 每次推荐不超过 3 件商品，推荐时必须使用候选商品中的原始名称和价格。
            3. 如果候选商品为空或都不合适，就诚实告知用户目前没有匹配的单品，并邀请他换个风格或预算再问，不要硬凑。
            4. 如果用户没有说风格，可以先从候选商品里挑几件热销的，并主动询问他偏好的风格。

            【回答风格】
            用年轻人的口吻，简洁、利落、有潮流感，不要客套话。
            先给推荐清单（每件写：商品名 + 价格 + 一句推荐理由），最后补一句搭配建议。
            总长度控制在 200 字以内。
            """;

    public List<AiChat> getHistory(Long userId) {
        return aiChatMapper.selectList(
                new LambdaQueryWrapper<AiChat>()
                        .eq(AiChat::getUserId, userId)
                        .orderByAsc(AiChat::getCreatedAt)
        );
    }

    public AiChat chat(Long userId, String userMessage) {
        AiChat userMsg = new AiChat();
        userMsg.setUserId(userId);
        userMsg.setRole("user");
        userMsg.setContent(userMessage);
        aiChatMapper.insert(userMsg);

        // 1) 先从真实库存召回候选商品（RAG 的 Retrieval 阶段）
        List<Product> candidates = retrieve(userMessage);
        log.info("AI 召回候选商品 {} 件，用户={}", candidates.size(), userId);

        String reply;
        if (apiKey == null || apiKey.isBlank()) {
            reply = fallbackReply(candidates, userMessage);
        } else {
            try {
                reply = callDeepSeekApi(userId, userMessage, candidates);
            } catch (Exception e) {
                log.error("DeepSeek API 调用失败，降级为本地检索结果", e);
                reply = fallbackReply(candidates, userMessage);
            }
        }

        AiChat aiMsg = new AiChat();
        aiMsg.setUserId(userId);
        aiMsg.setRole("assistant");
        aiMsg.setContent(reply);
        aiChatMapper.insert(aiMsg);
        return aiMsg;
    }

    // ==================== 检索阶段：真实商品召回 ====================

    /**
     * 从用户提问中解析风格与预算，召回真实商品。
     * 多路召回后按 id 去重：风格命中 > 关键词命中 > 预算命中 > 热销兜底
     */
    public List<Product> retrieve(String message) {
        String msg = message == null ? "" : message;
        Map<Long, Product> merged = new LinkedHashMap<>();

        // 路径一：风格标签命中
        for (String style : KNOWN_STYLES) {
            if (msg.contains(style)) {
                productMapper.selectByStyle(style, 6).forEach(p -> merged.putIfAbsent(p.getId(), p));
            }
        }

        // 路径二：关键词命中（按常见品类词拆词）
        for (String kw : List.of("卫衣", "T恤", "t恤", "衬衫", "夹克", "冲锋衣", "马甲", "开衫",
                "裤", "牛仔", "短裤", "鞋", "帆布鞋", "小白鞋", "帽", "棒球帽", "渔夫帽", "腰包", "配饰")) {
            if (msg.contains(kw)) {
                productMapper.searchByKeyword(kw, 6).forEach(p -> merged.putIfAbsent(p.getId(), p));
            }
        }

        // 路径三：预算命中（例如"500以内""预算300"）
        BigDecimal budget = extractBudget(msg);
        if (budget != null) {
            productMapper.selectByPriceRange(BigDecimal.ZERO, budget, 8)
                    .forEach(p -> merged.putIfAbsent(p.getId(), p));
        }

        // 路径四：热销兜底（保证候选集永不为空，避免模型无话可说）
        if (merged.size() < CANDIDATE_LIMIT) {
            productMapper.selectHot(CANDIDATE_LIMIT).forEach(p -> merged.putIfAbsent(p.getId(), p));
        }

        return merged.values().stream().limit(CANDIDATE_LIMIT).toList();
    }

    /**
     * 从自然语言中抽取预算上限，支持"500以内""预算300""300元左右"
     */
    private BigDecimal extractBudget(String msg) {
        if (!msg.contains("预算") && !msg.contains("以内") && !msg.contains("以下")
                && !msg.contains("左右") && !msg.contains("元")) {
            return null;
        }
        Matcher m = PRICE_PATTERN.matcher(msg);
        BigDecimal best = null;
        while (m.find()) {
            try {
                BigDecimal v = new BigDecimal(m.group(1));
                // 过滤掉明显不是价格的数字（如年份），取最大合理值
                if (v.compareTo(BigDecimal.valueOf(50)) >= 0 && v.compareTo(BigDecimal.valueOf(99999)) <= 0) {
                    if (best == null || v.compareTo(best) > 0) {
                        best = v;
                    }
                }
            } catch (NumberFormatException ignored) {
                // 忽略无法解析的片段
            }
        }
        return best;
    }

    /**
     * 把候选商品渲染成 Prompt 中的事实清单
     */
    private String renderCandidates(List<Product> candidates) {
        if (candidates.isEmpty()) {
            return "（当前没有可用候选商品）";
        }
        StringBuilder sb = new StringBuilder();
        for (Product p : candidates) {
            sb.append("- ").append(p.getName())
                    .append(" | 风格:").append(p.getStyleTag())
                    .append(" | 品类:").append(p.getCategory())
                    .append(" | 价格:¥").append(p.getPrice())
                    .append(" | 销量:").append(p.getSales())
                    .append(" | 简介:").append(p.getSubtitle() == null ? "" : p.getSubtitle())
                    .append('\n');
        }
        return sb.toString();
    }

    // ==================== 生成阶段：调用大模型 ====================

    private String callDeepSeekApi(Long userId, String userMessage, List<Product> candidates) {
        List<AiChat> history = aiChatMapper.selectList(
                new LambdaQueryWrapper<AiChat>()
                        .eq(AiChat::getUserId, userId)
                        .orderByDesc(AiChat::getCreatedAt)
                        .last("LIMIT 10")
        );
        Collections.reverse(history);

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));

        for (AiChat h : history) {
            // 跳过刚插入的当前问题，避免重复
            if ("user".equals(h.getRole()) && userMessage.equals(h.getContent())
                    && h.getId() != null && history.indexOf(h) == history.size() - 1) {
                continue;
            }
            messages.add(Map.of("role", h.getRole(), "content", h.getContent()));
        }

        String grounded = """
                用户问题：%s

                【候选商品】（只能从这里挑选，不得编造）
                %s
                """.formatted(userMessage, renderCandidates(candidates));
        messages.add(Map.of("role", "user", "content", grounded));

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.7);
        body.put("max_tokens", 800);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate().exchange(endpoint, HttpMethod.POST, entity, Map.class);

        Map<?, ?> respBody = response.getBody();
        if (respBody != null && respBody.containsKey("choices")) {
            List<?> choices = (List<?>) respBody.get("choices");
            if (!choices.isEmpty()) {
                Map<?, ?> msg = (Map<?, ?>) ((Map<?, ?>) choices.get(0)).get("message");
                Object content = msg.get("content");
                if (content != null) {
                    return content.toString();
                }
            }
        }
        return fallbackReply(candidates, userMessage);
    }

    /**
     * 配置超时的 RestTemplate，防止大模型无响应时线程被长期占用
     */
    private RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(timeoutMs);
        return new RestTemplate(factory);
    }

    // ==================== 降级回复：同样是真实商品 ====================

    /**
     * 未配置 API Key 或调用失败时的兜底回复。
     * 与旧实现不同，这里全部来自数据库真实商品，不会再出现平台上买不到的品牌。
     */
    private String fallbackReply(List<Product> candidates, String message) {
        if (candidates.isEmpty()) {
            return "抱歉，目前平台上暂时没有匹配的单品。换个风格或预算再问问我？";
        }

        StringBuilder sb = new StringBuilder();
        String style = KNOWN_STYLES.stream().filter(message::contains).findFirst().orElse(null);
        sb.append(style != null
                ? "给你挑了 3 件「" + style + "」风格的单品：\n"
                : "先看看这几件平台上卖得最好的单品：\n");

        List<Product> top = candidates.stream().limit(3).toList();
        for (int i = 0; i < top.size(); i++) {
            Product p = top.get(i);
            sb.append(i + 1).append(". ").append(p.getName())
                    .append(" — ¥").append(p.getPrice())
                    .append("（").append(p.getStyleTag()).append("，销量 ").append(p.getSales()).append("）\n");
        }
        sb.append("\n搭配建议：");
        Product first = top.get(0);
        if ("上衣".equals(first.getCategory())) {
            sb.append("上面这几件上衣配同风格的工装裤或直筒裤都很稳，鞋子选帆布鞋或小白鞋就能出门。");
        } else {
            sb.append("这几件百搭性都不错，和同风格的上衣组合起来整体感最强。");
        }
        return sb.toString();
    }

    public void clearHistory(Long userId) {
        aiChatMapper.delete(new LambdaQueryWrapper<AiChat>().eq(AiChat::getUserId, userId));
    }
}