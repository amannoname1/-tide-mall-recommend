package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.ProductSize;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.ProductSizeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 尺码助手。
 *
 * <h3>为什么值得做</h3>
 * 潮牌退货里尺码不合占了大头。尺码表只是"查表"，
 * 真正有价值的是<b>结合用户身材给出建议</b>，并解释推荐理由。
 *
 * <h3>两层推荐策略</h3>
 * <ol>
 *   <li><b>规则匹配</b>：用商品尺码表里的建议身高/体重区间，
 *       找出覆盖用户身材的尺码；多个命中时取最接近区间中心的；</li>
 *   <li><b>体型修正</b>：偏壮选大一码、偏瘦选小一码，
 *       这是服装导购的通用经验，也是让推荐"更懂人"的关键。</li>
 * </ol>
 *
 * <h3>可信度</h3>
 * 输出同时带上 {@code confidence} 与 {@code reason}：
 * 有精确规则命中就是 high，只能靠估算就是 low。
 * 让用户知道"这是有依据的"还是"仅供参考"，比给个数字更负责。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SizeAssistantService {

    private final ProductSizeMapper sizeMapper;
    private final ProductMapper productMapper;

    /**
     * 商品的尺码表
     */
    public List<ProductSize> sizeChart(Long productId) {
        return sizeMapper.selectList(new LambdaQueryWrapper<ProductSize>()
                .eq(ProductSize::getProductId, productId)
                .orderByAsc(ProductSize::getSortOrder));
    }

    /**
     * 为用户推荐尺码
     *
     * @param height 身高cm
     * @param weight 体重kg
     * @param bodyType 体型 偏瘦/标准/偏壮
     */
    public Map<String, Object> recommend(Long productId, Integer height, Integer weight, String bodyType) {
        Map<String, Object> out = new LinkedHashMap<>();

        List<ProductSize> sizes = sizeChart(productId);
        if (sizes.isEmpty()) {
            out.put("available", false);
            out.put("message", "该商品暂未提供尺码信息");
            return out;
        }

        Product p = productMapper.selectById(productId);
        String category = p != null ? p.getCategory() : "";
        out.put("category", category);
        out.put("sizeChart", sizes);

        // 配饰类只有均码，不需要计算
        if (sizes.size() == 1) {
            ProductSize only = sizes.get(0);
            out.put("available", true);
            out.put("recommended", only.getSizeLabel());
            out.put("confidence", "high");
            out.put("reason", "该商品为「" + only.getSizeLabel() + "」，无需选择尺码");
            out.put("alternatives", List.of());
            return out;
        }

        // 没有身体数据：给出整个尺码表让用户自己看
        if (height == null || weight == null) {
            out.put("available", false);
            out.put("message", "完善身高体重后可获得个性化尺码建议");
            out.put("needProfile", true);
            return out;
        }

        // ---- 1) 规则匹配：找出覆盖用户身材的尺码 ----
        List<Scored> hits = new ArrayList<>();
        for (ProductSize s : sizes) {
            Integer hMin = s.getHeightMin();
            Integer hMax = s.getHeightMax();
            Integer wMin = s.getWeightMin();
            Integer wMax = s.getWeightMax();
            if (hMin == null || hMax == null || wMin == null || wMax == null) {
                continue;
            }
            boolean hIn = height >= hMin && height <= hMax;
            boolean wIn = weight >= wMin && weight <= wMax;
            if (hIn && wIn) {
                // 命中越"居中"分数越高：离区间边界越远越好
                double hCenter = (hMin + hMax) / 2.0;
                double wCenter = (wMin + wMax) / 2.0;
                double dist = Math.abs(height - hCenter) / Math.max((hMax - hMin) / 2.0, 1)
                        + Math.abs(weight - wCenter) / Math.max((wMax - wMin) / 2.0, 1);
                hits.add(new Scored(s, -dist));
            }
        }

        String recommended;
        String confidence;
        String reason;

        if (!hits.isEmpty()) {
            hits.sort((a, b) -> Double.compare(b.score, a.score));
            recommended = hits.get(0).size.getSizeLabel();
            confidence = "high";
            reason = "你的身高 " + height + "cm、体重 " + weight + "kg 落在该尺码的建议区间内";
        } else {
            // ---- 2) 没命中：按体重找最接近的尺码 ----
            ProductSize nearest = null;
            double bestDist = Double.MAX_VALUE;
            for (ProductSize s : sizes) {
                if (s.getWeightMin() == null || s.getWeightMax() == null) {
                    continue;
                }
                double center = (s.getWeightMin() + s.getWeightMax()) / 2.0;
                double d = Math.abs(weight - center);
                if (d < bestDist) {
                    bestDist = d;
                    nearest = s;
                }
            }
            if (nearest == null) {
                out.put("available", false);
                out.put("message", "尺码信息不完整，无法推荐");
                return out;
            }
            recommended = nearest.getSizeLabel();
            confidence = "medium";
            reason = "身高体重未精确落在某个区间，已按体重为你匹配最接近的尺码";
        }

        // ---- 3) 体型修正 ----
        String note = null;
        if ("偏壮".equals(bodyType)) {
            String bigger = nextSize(sizes, recommended, 1);
            if (bigger != null) {
                reason += "；体型偏壮，建议选大一码";
                recommended = bigger;
                note = "已根据体型调整";
            }
        } else if ("偏瘦".equals(bodyType)) {
            String smaller = nextSize(sizes, recommended, -1);
            if (smaller != null) {
                reason += "；体型偏瘦，建议选小一码";
                recommended = smaller;
                note = "已根据体型调整";
            }
        }

        // 备选：相邻尺码
        List<String> alts = new ArrayList<>();
        String prev = nextSize(sizes, recommended, -1);
        String next = nextSize(sizes, recommended, 1);
        if (prev != null) alts.add(prev);
        if (next != null) alts.add(next);

        out.put("available", true);
        out.put("recommended", recommended);
        out.put("confidence", confidence);
        out.put("reason", reason);
        out.put("note", note);
        out.put("alternatives", alts);
        return out;
    }

    /**
     * 取相邻尺码（offset = -1 上一档，+1 下一档）
     */
    private String nextSize(List<ProductSize> sizes, String current, int offset) {
        int idx = -1;
        for (int i = 0; i < sizes.size(); i++) {
            if (sizes.get(i).getSizeLabel().equals(current)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return null;
        }
        int target = idx + offset;
        if (target < 0 || target >= sizes.size()) {
            return null;
        }
        return sizes.get(target).getSizeLabel();
    }

    /** 带分数的候选尺码 */
    private static class Scored {
        final ProductSize size;
        final double score;

        Scored(ProductSize size, double score) {
            this.size = size;
            this.score = score;
        }
    }
}