-- ============================================================
-- 用户自主上架商品（C2C 出售）
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 给 t_product 加上"谁上架的"标记
--   seller_type = 0 平台商品（管理员维护）
--   seller_type = 1 个人卖家（普通用户上架）
-- ------------------------------------------------------------
ALTER TABLE t_product
  ADD COLUMN seller_id BIGINT DEFAULT NULL COMMENT '上架人 user_id，平台商品为 NULL',
  ADD COLUMN seller_type TINYINT DEFAULT 0 COMMENT '0平台 1个人卖家',
  ADD COLUMN condition_level VARCHAR(20) DEFAULT NULL COMMENT '成色：全新/仅试穿/九成新/八成新',
  ADD COLUMN sold_out TINYINT DEFAULT 0 COMMENT '个人商品是否已售出',
  ADD INDEX idx_seller (seller_id),
  ADD INDEX idx_seller_type (seller_type, status);

-- 历史数据标记为平台商品
UPDATE t_product SET seller_type = 0 WHERE seller_type IS NULL;

-- ------------------------------------------------------------
-- 个人上架审核记录（简化：默认直接通过，保留表结构与状态位）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_listing_request;
CREATE TABLE t_listing_request (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    product_id  BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    price       DECIMAL(10,2) NOT NULL,
    quantity    INT         NOT NULL DEFAULT 1,
    -- 0待审核 1已通过 2已拒绝 3已下架
    status      TINYINT     DEFAULT 1,
    reject_reason VARCHAR(300) DEFAULT NULL,
    created_at  DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id, created_at DESC),
    KEY idx_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人上架记录';

SELECT '商品总数' AS info, COUNT(*) AS cnt FROM t_product
UNION ALL SELECT '个人卖家商品', COUNT(*) FROM t_product WHERE seller_type = 1;