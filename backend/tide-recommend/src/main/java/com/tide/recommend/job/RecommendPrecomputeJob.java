package com.tide.recommend.job;

import com.tide.recommend.service.ItemCFService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * ItemCF 离线预计算定时任务。
 *
 * 触发时机：
 * 1. 应用启动后（仅当相似度矩阵为空时）自动跑一次，保证首次部署即有推荐可用；
 * 2. 每天凌晨 3 点定时重算，纳入最新行为数据。
 *
 * 之所以放在离线跑，是因为相似度计算复杂度为 O(物品数²)，
 * 在线同步计算会随商品增长迅速拖垮响应时间。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendPrecomputeJob {

    private final ItemCFService itemCFService;

    /** 统计最近 N 天的行为，0 表示不限时间窗口 */
    @Value("${recommend.precompute.days-window:90}")
    private int daysWindow;

    /** 是否在启动时自动预计算（矩阵为空时） */
    @Value("${recommend.precompute.on-startup:true}")
    private boolean onStartup;

    /**
     * 启动后自动预计算：避免刚部署时推荐为空
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!onStartup) {
            return;
        }
        try {
            if (itemCFService.isPrecomputed()) {
                log.info("ItemCF 相似度矩阵已存在，跳过启动预计算");
                return;
            }
            log.info("首次启动，开始 ItemCF 离线预计算...");
            itemCFService.precompute(daysWindow);
        } catch (Exception e) {
            // 预计算失败不能影响服务启动，在线链路会自动降级到内容推荐 + 热门兜底
            log.error("启动预计算失败，推荐将降级为热门兜底", e);
        }
    }

    /**
     * 每天凌晨 3 点重算
     */
    @Scheduled(cron = "${recommend.precompute.cron:0 0 3 * * ?}")
    public void scheduledPrecompute() {
        try {
            log.info("定时任务触发 ItemCF 离线预计算...");
            itemCFService.precompute(daysWindow);
        } catch (Exception e) {
            log.error("定时预计算失败", e);
        }
    }
}