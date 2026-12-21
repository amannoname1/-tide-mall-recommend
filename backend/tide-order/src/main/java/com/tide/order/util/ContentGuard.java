package com.tide.order.util;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 评价内容文明性检查。
 *
 * <p>为什么要做：评价是公开内容，脏话和人身攻击会直接影响平台观感，
 * 也会让其他买家不适。这里在发布前拦截，属于最基本的内容治理。
 *
 * <p>检测策略分两层：
 * <ol>
 *   <li><b>词表匹配</b>：覆盖常见脏话、侮辱性词汇；</li>
 *   <li><b>变形识别</b>：把"你 妈""你*妈""尼玛"这类中间插符号、同音替换的写法
 *       先归一化再匹配，避免简单绕过。</li>
 * </ol>
 *
 * <p>宁可漏过一些含蓄的讽刺，也不能误伤正常表达，所以只拦截明确的不文明词汇。
 */
public final class ContentGuard {

    private ContentGuard() {
    }

    /** 明确的不文明词汇。命中任一即拒绝发布。 */
    private static final List<String> BAD_WORDS = Arrays.asList(
            // 直接侮辱
            "你妈", "你妈的", "妈的", "他妈的", "tm的", "tmd", "卧槽", "我操", "我草",
            "操你", "草你", "日你", "狗日", "傻逼", "傻b", "sb", "煞笔", "沙比",
            "草泥马", "尼玛", "吗的", "马的",
            "智障", "弱智", "脑残", "废物", "垃圾货", "去死", "滚蛋", "杂种", "贱人",
            "婊子", "妓女", "混蛋", "王八蛋", "畜生", "狗东西",
            // 英语
            "fuck", "shit", "bitch", "asshole", "damn you"
    );

    /** 归一化时要去掉的干扰字符：空格、常见标点、星号 */
    private static final Pattern NOISE = Pattern.compile("[\\s\\p{Punct}·、，。！？：；“”‘’（）【】《》…—*=~`|\\\\/]+");

    /**
     * 单字脏话的组合规则。
     *
     * <p>「操」「草」单独拿出来判定误伤率太高——"体操""操作""操场""节操""草绿"
     * 都是正常词，归一化后无法用位置区分。所以改成只匹配能明确判断的组合：
     * <ul>
     *   <li>后面直接跟语气词或脏字："操了""操你""操蛋""草了"</li>
     *   <li>叠字："操操""草草"</li>
     *   <li>整句只有一个字："操"（说明用户就在骂人）</li>
     * </ul>
     * 宁可漏掉少数绕过的写法，也不能把正常表达挡在门外。
     */
    private static final Pattern SOLO_BAD = Pattern.compile(
            // 句首的"操""草"：正常词不会出现在句首（"草绿"是唯一的例外，单独排除）
            "^(操|草)(?!绿)|(操|草)(了|你|他|蛋|逼|死|妈的)|(操操|草草)");

    /**
     * 检查文本是否包含不文明内容。
     *
     * @param text 待检查的评价正文
     * @return 命中的违规词，空列表表示通过
     */
    public static List<String> findViolations(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        // 归一化：转小写 + 去掉所有空白和标点
        String normalized = NOISE.matcher(text.toLowerCase()).replaceAll("");

        List<String> hits = BAD_WORDS.stream()
                .filter(w -> normalized.contains(w.toLowerCase()))
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        // 组合规则匹配
        if (SOLO_BAD.matcher(normalized).find()) {
            hits.add("操/草");
        }
        // 整句话就一个"操"或"草"，同样算骂人
        if (normalized.equals("操") || normalized.equals("草")) {
            hits.add("操/草");
        }
        return hits;
    }

    /**
     * 是否包含不文明内容
     */
    public static boolean isObscene(String text) {
        return !findViolations(text).isEmpty();
    }
}