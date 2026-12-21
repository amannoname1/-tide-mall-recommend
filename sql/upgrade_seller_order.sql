-- ============================================================
-- 卖家视角：C2C 订单闭环
--   买家下单 → 卖家看到该订单 → 卖家发货 → 买家确认收货
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 订单表补卖家字段
--   seller_id 为空表示平台自营（管理员统一发货）
-- ------------------------------------------------------------
ALTER TABLE t_order
  ADD COLUMN seller_id BIGINT DEFAULT NULL COMMENT '卖家 user_id，平台自营为 NULL',
  ADD COLUMN shipped_by_seller TINYINT DEFAULT 0 COMMENT '1=卖家手动发货 0=平台发货',
  ADD INDEX idx_seller (seller_id, created_at DESC);

-- ------------------------------------------------------------
-- 订单明细补卖家信息
--   一个订单可能同时包含平台商品和个人商品，拆到明细上更准确
-- ------------------------------------------------------------
ALTER TABLE t_order_item
  ADD COLUMN seller_id BIGINT DEFAULT NULL COMMENT '该商品的卖家，平台商品为 NULL',
  ADD INDEX idx_seller (seller_id);

-- 回填历史数据：明细关联到商品卖家
UPDATE t_order_item oi
  JOIN t_product p ON p.id = oi.product_id
SET oi.seller_id = p.seller_id
WHERE p.seller_type = 1 AND p.seller_id IS NOT NULL;

-- 回填订单级卖家：只含一个卖家时直接落库
UPDATE t_order o
SET o.seller_id = (
    SELECT oi.seller_id FROM t_order_item oi
    WHERE oi.order_id = o.id AND oi.seller_id IS NOT NULL
    LIMIT 1
)
WHERE o.seller_id IS NULL;

SELECT '订单总数' AS info, COUNT(*) AS cnt FROM t_order
UNION ALL SELECT '含个人卖家的明细', COUNT(*) FROM t_order_item WHERE seller_id IS NOT NULL;