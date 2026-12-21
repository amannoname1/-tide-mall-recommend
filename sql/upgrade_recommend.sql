-- ============================================================
-- 推荐算法升级：ItemCF 物品相似度矩阵 + 离线预计算
-- 兼容 MySQL 5.7 / 8.0
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 1. 物品相似度矩阵（离线预计算结果）
--    由 RecommendPrecomputeJob 定时任务写入，
--    在线请求只做 O(1) 查表，不再全表扫描用户行为。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_item_sim (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    item_id     BIGINT       NOT NULL COMMENT '物品ID',
    similar_id  BIGINT       NOT NULL COMMENT '相似物品ID',
    score       DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '相似度得分(0~1)',
    updated_at  DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_similar (item_id, similar_id),
    KEY idx_item_score (item_id, score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物品相似度矩阵(ItemCF离线预计算)';

-- ------------------------------------------------------------
-- 2. 商品热度分表（时间衰减后的实时热度）
--    替代原先只看 sales 字段的粗糙做法
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_item_hot (
    item_id     BIGINT        NOT NULL COMMENT '物品ID',
    hot_score   DECIMAL(12,6) NOT NULL DEFAULT 0 COMMENT '综合热度分(含时间衰减)',
    updated_at  DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品热度分(含时间衰减)';

-- ------------------------------------------------------------
-- 3. 推荐效果评估指标表（用于论文实验章节）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_rec_metric (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    metric_name VARCHAR(50)  NOT NULL COMMENT '指标名 precision/recall/coverage',
    metric_value DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '指标值',
    k_value     INT          DEFAULT 10 COMMENT 'Top-K 的 K 值',
    algorithm   VARCHAR(50)  DEFAULT 'hybrid' COMMENT '算法标识',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推荐效果评估指标';

-- ------------------------------------------------------------
-- 4. 用户行为表补充索引：离线预计算按时间窗口扫描，需要 created_at 索引
-- ------------------------------------------------------------
-- 若已存在同名索引会报错，可忽略
ALTER TABLE t_user_behavior ADD INDEX idx_created_at (created_at);