-- ============================================================
-- 仿得物三大核心机制
--   ① 鉴定与溯源（正品信任）
--   ② 求购/出价撮合（价格发现）
--   ③ 价格走势（行情可视化）
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- ① 鉴定证书表
--    每件"入库批次"生成一张鉴定证书，买家可用鉴定码查询真伪。
--    cert_no 形如 TIDE-XXXX-XXXX，唯一且不可猜测。
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_product_cert;
CREATE TABLE t_product_cert (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    cert_no      VARCHAR(32)  NOT NULL COMMENT '鉴定码（对外展示）',
    product_id   BIGINT       NOT NULL COMMENT '商品ID',
    order_id     BIGINT       DEFAULT NULL COMMENT '关联订单（可空，平台批次鉴定时为空）',
    batch_no     VARCHAR(40)  DEFAULT NULL COMMENT '批次号',
    -- 鉴定结果
    result       TINYINT      DEFAULT 1 COMMENT '1正品 0存疑',
    inspector    VARCHAR(50)  DEFAULT NULL COMMENT '鉴定师',
    material     VARCHAR(200) DEFAULT NULL COMMENT '材质检测结论',
    remark       VARCHAR(300) DEFAULT NULL COMMENT '备注',
    -- 防篡改：把关键字段拼接后做哈希，任何篡改都能被发现
    sign_hash    VARCHAR(64)  DEFAULT NULL COMMENT '内容签名，用于校验未被篡改',
    verified_at  DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '鉴定时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cert_no (cert_no),
    KEY idx_product (product_id),
    KEY idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品鉴定证书';

-- ------------------------------------------------------------
-- ② 卖家挂单（卖盘）
--    得物模式：卖家挂出"我以 X 元出售"的单子。
--    这里简化为平台内用户挂卖，status：1在售 0已成交 2已撤单
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_sell_listing;
CREATE TABLE t_sell_listing (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    product_id   BIGINT       NOT NULL COMMENT '商品ID',
    seller_id    BIGINT       NOT NULL COMMENT '卖家用户ID',
    price        DECIMAL(10,2) NOT NULL COMMENT '挂单价格',
    quantity     INT          DEFAULT 1 COMMENT '可售数量',
    status       TINYINT      DEFAULT 1 COMMENT '1在售 0已成交 2已撤单',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_product_status (product_id, status, price),
    KEY idx_seller (seller_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卖家挂单（卖盘）';

-- ------------------------------------------------------------
-- ③ 买家求购出价（买盘）
--    status：0待撮合 1已成交 2已取消
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_buy_ask;
CREATE TABLE t_buy_ask (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    product_id   BIGINT       NOT NULL COMMENT '商品ID',
    buyer_id     BIGINT       NOT NULL COMMENT '买家用户ID',
    price        DECIMAL(10,2) NOT NULL COMMENT '出价',
    quantity     INT          DEFAULT 1 COMMENT '求购数量',
    status       TINYINT      DEFAULT 0 COMMENT '0待撮合 1已成交 2已取消',
    matched_order_id BIGINT   DEFAULT NULL COMMENT '成交后关联的订单ID',
    matched_listing_id BIGINT DEFAULT NULL COMMENT '成交时匹配的挂单ID',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    matched_at   DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_product_status_price (product_id, status, price DESC),
    KEY idx_buyer (buyer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='买家求购出价（买盘）';

-- ------------------------------------------------------------
-- ④ 成交历史（价格走势的数据源）
--    每次撮合成交或直接购买都写一条，用于绘制价格曲线
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_price_history;
CREATE TABLE t_price_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    product_id  BIGINT       NOT NULL,
    price       DECIMAL(10,2) NOT NULL COMMENT '成交价',
    source      VARCHAR(20)  DEFAULT 'direct' COMMENT 'direct直接购买 / matched撮合成交',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_product_time (product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成交价格历史';

-- ------------------------------------------------------------
-- 演示数据：为每个商品生成一条平台挂单（价格=当前售价），
-- 让求购撮合立刻有卖盘可用。
-- ------------------------------------------------------------
DELETE FROM t_sell_listing;
INSERT INTO t_sell_listing (product_id, seller_id, price, quantity, status)
SELECT p.id, 1, p.price, GREATEST(FLOOR(p.stock / 50), 1), 1
FROM t_product p
WHERE p.status = 1;

-- 历史成交价：用已有订单补一些曲线数据，便于演示价格走势
DELETE FROM t_price_history;
INSERT INTO t_price_history (product_id, price, source, created_at)
SELECT oi.product_id, oi.price, 'direct', o.created_at
FROM t_order_item oi
JOIN t_order o ON o.id = oi.order_id;