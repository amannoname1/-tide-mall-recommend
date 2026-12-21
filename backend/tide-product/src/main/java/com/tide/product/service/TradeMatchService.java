package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.BuyAsk;
import com.tide.common.entity.PriceHistory;
import com.tide.common.entity.Product;
import com.tide.common.entity.SellListing;
import com.tide.product.mapper.BuyAskMapper;
import com.tide.product.mapper.PriceHistoryMapper;
import com.tide.product.mapper.ProductMapper;
import com.tide.product.mapper.SellListingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 求购/出价撮合引擎（仿得物交易模型）。
 *
 * <h3>得物模式的本质</h3>
 * 普通电商是"平台定价，买家接受或走开"。得物引入了<b>双边市场</b>：
 * <ul>
 *   <li><b>卖盘</b>（t_sell_listing）：卖家挂出"我以 X 元卖"；</li>
 *   <li><b>买盘</b>（t_buy_ask）：买家挂出"我愿意出 Y 元买"；</li>
 *   <li>当 <b>Y ≥ X</b> 时撮合成交，成交价取 <b>卖家挂单价 X</b>
 *       （与得物一致：买家出价高于最低卖价时，按最低卖价成交，对买家有利）。</li>
 * </ul>
 *
 * <h3>撮合优先级</h3>
 * <ol>
 *   <li>买盘按<b>出价从高到低</b>排队（价格优先）；</li>
 *   <li>同价位按<b>下单时间从早到晚</b>（时间优先）；</li>
 *   <li>卖盘按<b>挂价从低到高</b>排队。</li>
 * </ol>
 *
 * <h3>并发安全</h3>
 * 多个买家同时求购同一商品时，可能都看到"还有 1 件可卖"。
 * 这里用<b>条件更新</b>（UPDATE ... WHERE quantity >= n AND status = 1）
 * 让数据库保证原子性：更新成功的那个事务才算抢到，
 * 失败的重试下一档卖盘。这与项目里抽签防超卖用的是同一思路。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeMatchService {

    private final SellListingMapper listingMapper;
    private final BuyAskMapper askMapper;
    private final ProductMapper productMapper;
    private final PriceHistoryMapper priceHistoryMapper;

    /**
     * 买家出价求购。
     *
     * <p>若当前有价格合适的卖盘则立即成交；否则挂单等待。
     *
     * @return 结果：immediate=true 表示立即成交
     */
    @Transactional
    public Map<String, Object> placeAsk(Long productId, Long buyerId, BigDecimal price, int quantity) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            result.put("success", false);
            result.put("message", "出价必须大于 0");
            return result;
        }
        if (quantity <= 0) {
            result.put("success", false);
            result.put("message", "数量必须大于 0");
            return result;
        }

        Product p = productMapper.selectById(productId);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            result.put("success", false);
            result.put("message", "商品不存在或已下架");
            return result;
        }

        // 先尝试立即撮合
        SellListing matched = tryMatch(productId, price, quantity);
        if (matched != null) {
            // 立即成交：记录求购单（已成交状态）便于留痕
            BuyAsk ask = new BuyAsk();
            ask.setProductId(productId);
            ask.setBuyerId(buyerId);
            ask.setPrice(price);
            ask.setQuantity(quantity);
            ask.setStatus(BuyAsk.MATCHED);
            ask.setMatchedListingId(matched.getId());
            ask.setMatchedAt(LocalDateTime.now());
            askMapper.insert(ask);

            recordPrice(productId, matched.getPrice(), "matched");

            result.put("success", true);
            result.put("immediate", true);
            result.put("message", "出价成功，已按 ¥" + matched.getPrice() + " 成交");
            result.put("dealPrice", matched.getPrice());
            result.put("askId", ask.getId());
            return result;
        }

        // 不能立即成交 → 挂单
        BuyAsk ask = new BuyAsk();
        ask.setProductId(productId);
        ask.setBuyerId(buyerId);
        ask.setPrice(price);
        ask.setQuantity(quantity);
        ask.setStatus(BuyAsk.PENDING);
        askMapper.insert(ask);

        result.put("success", true);
        result.put("immediate", false);
        result.put("message", "当前卖价高于你的出价，已挂单求购，有人接单会自动成交");
        result.put("askId", ask.getId());
        result.put("lowestListing", lowestSellPrice(productId));
        return result;
    }

    /**
     * 卖家挂单：以指定价格出售商品
     */
    @Transactional
    public Map<String, Object> placeListing(Long productId, Long sellerId, BigDecimal price, int quantity) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            result.put("success", false);
            result.put("message", "挂价必须大于 0");
            return result;
        }
        if (quantity <= 0) {
            result.put("success", false);
            result.put("message", "数量必须大于 0");
            return result;
        }

        SellListing listing = new SellListing();
        listing.setProductId(productId);
        listing.setSellerId(sellerId);
        listing.setPrice(price);
        listing.setQuantity(quantity);
        listing.setStatus(SellListing.ON_SALE);
        listingMapper.insert(listing);

        // 新挂单可能导致已有求购单成交
        int matchedCount = settlePendingAsks(productId);

        result.put("success", true);
        result.put("message", matchedCount > 0
                ? "挂单成功，已与 " + matchedCount + " 条求购单成交"
                : "挂单成功");
        result.put("matchedAsks", matchedCount);
        return result;
    }

    /**
     * 尝试撮合：找到价格 ≤ 买入价 的最低卖盘，并原子扣减
     *
     * @return 成交的卖盘；没有可成交的返回 null
     */
    private SellListing tryMatch(Long productId, BigDecimal maxPrice, int quantity) {
        // 卖盘按价格升序（价格优先）
        List<SellListing> candidates = listingMapper.selectList(
                new LambdaQueryWrapper<SellListing>()
                        .eq(SellListing::getProductId, productId)
                        .eq(SellListing::getStatus, SellListing.ON_SALE)
                        .ge(SellListing::getQuantity, quantity)
                        .le(SellListing::getPrice, maxPrice)
                        .orderByAsc(SellListing::getPrice)
                        .orderByAsc(SellListing::getCreatedAt));

        for (SellListing l : candidates) {
            // 条件更新保证并发安全：只有剩余数量仍足够时才扣减成功
            LambdaUpdateWrapper<SellListing> uw = new LambdaUpdateWrapper<SellListing>()
                    .eq(SellListing::getId, l.getId())
                    .eq(SellListing::getStatus, SellListing.ON_SALE)
                    .ge(SellListing::getQuantity, quantity)
                    .setSql("quantity = quantity - " + quantity);

            int updated = listingMapper.update(null, uw);
            if (updated == 0) {
                // 被其他线程抢先，尝试下一档卖盘
                continue;
            }

            // 扣减成功后判断是否售罄
            SellListing fresh = listingMapper.selectById(l.getId());
            if (fresh != null && fresh.getQuantity() != null && fresh.getQuantity() <= 0) {
                SellListing sold = new SellListing();
                sold.setId(l.getId());
                sold.setStatus(SellListing.SOLD);
                listingMapper.updateById(sold);
            }
            l.setQuantity(quantity);
            return l;
        }
        return null;
    }

    /**
     * 有新卖盘时，尝试让已挂单的求购按价格优先依次成交
     *
     * @return 成交条数
     */
    @Transactional
    public int settlePendingAsks(Long productId) {
        List<BuyAsk> asks = askMapper.selectList(
                new LambdaQueryWrapper<BuyAsk>()
                        .eq(BuyAsk::getProductId, productId)
                        .eq(BuyAsk::getStatus, BuyAsk.PENDING)
                        .orderByDesc(BuyAsk::getPrice)
                        .orderByAsc(BuyAsk::getCreatedAt));

        int matched = 0;
        for (BuyAsk ask : asks) {
            SellListing l = tryMatch(productId, ask.getPrice(), ask.getQuantity() == null ? 1 : ask.getQuantity());
            if (l == null) {
                continue;
            }
            BuyAsk upd = new BuyAsk();
            upd.setId(ask.getId());
            upd.setStatus(BuyAsk.MATCHED);
            upd.setMatchedListingId(l.getId());
            upd.setMatchedAt(LocalDateTime.now());
            askMapper.updateById(upd);

            recordPrice(productId, l.getPrice(), "matched");
            matched++;
        }
        return matched;
    }

    /**
     * 盘口数据：当前最低卖价 / 最高买价 / 在售数量
     */
    public Map<String, Object> market(Long productId) {
        Map<String, Object> m = new LinkedHashMap<>();

        List<SellListing> listings = listingMapper.selectList(
                new LambdaQueryWrapper<SellListing>()
                        .eq(SellListing::getProductId, productId)
                        .eq(SellListing::getStatus, SellListing.ON_SALE)
                        .orderByAsc(SellListing::getPrice));

        List<BuyAsk> asks = askMapper.selectList(
                new LambdaQueryWrapper<BuyAsk>()
                        .eq(BuyAsk::getProductId, productId)
                        .eq(BuyAsk::getStatus, BuyAsk.PENDING)
                        .orderByDesc(BuyAsk::getPrice));

        m.put("lowestSell", listings.isEmpty() ? null : listings.get(0).getPrice());
        m.put("highestBuy", asks.isEmpty() ? null : asks.get(0).getPrice());
        m.put("sellCount", listings.stream().mapToInt(l -> l.getQuantity() == null ? 0 : l.getQuantity()).sum());
        m.put("askCount", asks.size());

        // 卖盘档位（最多 5 档）
        m.put("sellLevels", listings.stream().limit(5)
                .map(l -> Map.of("price", l.getPrice(), "quantity", l.getQuantity()))
                .collect(Collectors.toList()));
        // 买盘档位（最多 5 档）
        m.put("buyLevels", asks.stream().limit(5)
                .map(a -> Map.of("price", a.getPrice(), "quantity", a.getQuantity()))
                .collect(Collectors.toList()));
        return m;
    }

    public BigDecimal lowestSellPrice(Long productId) {
        SellListing l = listingMapper.selectOne(new LambdaQueryWrapper<SellListing>()
                .eq(SellListing::getProductId, productId)
                .eq(SellListing::getStatus, SellListing.ON_SALE)
                .orderByAsc(SellListing::getPrice)
                .last("LIMIT 1"));
        return l == null ? null : l.getPrice();
    }

    /**
     * 我的求购单
     */
    public List<Map<String, Object>> myAsks(Long userId) {
        List<BuyAsk> asks = askMapper.selectList(new LambdaQueryWrapper<BuyAsk>()
                .eq(BuyAsk::getBuyerId, userId)
                .orderByDesc(BuyAsk::getCreatedAt)
                .last("LIMIT 50"));
        return enrich(asks.stream().map(a -> (Object) a).toList(), true);
    }

    /**
     * 我的挂单
     */
    public List<Map<String, Object>> myListings(Long userId) {
        List<SellListing> ls = listingMapper.selectList(new LambdaQueryWrapper<SellListing>()
                .eq(SellListing::getSellerId, userId)
                .orderByDesc(SellListing::getCreatedAt)
                .last("LIMIT 50"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SellListing l : ls) {
            Map<String, Object> m = new LinkedHashMap<>();
            Product p = productMapper.selectById(l.getProductId());
            m.put("id", l.getId());
            m.put("productId", l.getProductId());
            m.put("productName", p != null ? p.getName() : "已下架商品");
            m.put("productImage", p != null ? p.getImage() : null);
            m.put("price", l.getPrice());
            m.put("quantity", l.getQuantity());
            m.put("status", l.getStatus());
            m.put("createdAt", l.getCreatedAt());
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> enrich(List<Object> items, boolean isAsk) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : items) {
            BuyAsk a = (BuyAsk) o;
            Map<String, Object> m = new LinkedHashMap<>();
            Product p = productMapper.selectById(a.getProductId());
            m.put("id", a.getId());
            m.put("productId", a.getProductId());
            m.put("productName", p != null ? p.getName() : "已下架商品");
            m.put("productImage", p != null ? p.getImage() : null);
            m.put("price", a.getPrice());
            m.put("quantity", a.getQuantity());
            m.put("status", a.getStatus());
            m.put("createdAt", a.getCreatedAt());
            m.put("matchedAt", a.getMatchedAt());
            out.add(m);
        }
        return out;
    }

    /**
     * 取消求购
     */
    @Transactional
    public Map<String, Object> cancelAsk(Long userId, Long askId) {
        Map<String, Object> result = new LinkedHashMap<>();
        BuyAsk ask = askMapper.selectById(askId);
        if (ask == null || !ask.getBuyerId().equals(userId)) {
            result.put("success", false);
            result.put("message", "求购单不存在或无权操作");
            return result;
        }
        if (ask.getStatus() != BuyAsk.PENDING) {
            result.put("success", false);
            result.put("message", "该求购单已成交或已取消");
            return result;
        }
        BuyAsk upd = new BuyAsk();
        upd.setId(askId);
        upd.setStatus(BuyAsk.CANCELLED);
        askMapper.updateById(upd);
        result.put("success", true);
        result.put("message", "已取消求购");
        return result;
    }

    /**
     * 价格走势：按天聚合成交均价
     */
    public List<Map<String, Object>> priceTrend(Long productId, int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(Math.max(days, 1));
        List<PriceHistory> list = priceHistoryMapper.selectList(
                new LambdaQueryWrapper<PriceHistory>()
                        .eq(PriceHistory::getProductId, productId)
                        .ge(PriceHistory::getCreatedAt, since)
                        .orderByAsc(PriceHistory::getCreatedAt));

        // 按 日期 分组求均值
        Map<String, List<BigDecimal>> byDay = new LinkedHashMap<>();
        for (PriceHistory ph : list) {
            String day = ph.getCreatedAt().toLocalDate().toString();
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(ph.getPrice());
        }

        List<Map<String, Object>> out = new ArrayList<>();
        byDay.forEach((day, prices) -> {
            BigDecimal sum = prices.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal avg = sum.divide(BigDecimal.valueOf(prices.size()), 2, java.math.RoundingMode.HALF_UP);
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", day);
            pt.put("price", avg);
            pt.put("count", prices.size());
            out.add(pt);
        });
        out.sort(Comparator.comparing(m -> String.valueOf(m.get("date"))));
        return out;
    }

    private void recordPrice(Long productId, BigDecimal price, String source) {
        PriceHistory ph = new PriceHistory();
        ph.setProductId(productId);
        ph.setPrice(price);
        ph.setSource(source);
        priceHistoryMapper.insert(ph);
    }
}