-- ============================================================
-- ① 商品评价系统
-- ② 订单物流轨迹
-- ------------------------------------------------------------
-- 这两项补上了电商闭环里最关键的两块：
--   · 评价：用户买完能反馈，商品有了口碑数据，也能反哺推荐算法
--   · 物流：用户能看到货到哪了，而不是只有一个状态数字
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- ① 商品评价
--    约束：一个用户对一个订单里的同一商品只能评价一次
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_review;
CREATE TABLE t_review (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    product_id   BIGINT       NOT NULL COMMENT '商品ID',
    user_id      BIGINT       NOT NULL COMMENT '评价用户ID',
    order_id     BIGINT       NOT NULL COMMENT '关联订单ID（证明真实购买）',
    rating       TINYINT      NOT NULL COMMENT '评分 1-5',
    content      VARCHAR(1000) DEFAULT NULL COMMENT '评价内容',
    images       VARCHAR(500) DEFAULT NULL COMMENT '晒图URL，逗号分隔',
    style_tag    VARCHAR(20)  DEFAULT NULL COMMENT '评价时用户的风格标签（便于画像分析）',
    -- 商家/管理员回复
    reply        VARCHAR(500) DEFAULT NULL COMMENT '官方回复',
    reply_at     DATETIME     DEFAULT NULL,
    -- 有用数，用于排序
    helpful      INT          DEFAULT 0 COMMENT '有用数',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_order_product (user_id, order_id, product_id),
    KEY idx_product_time (product_id, created_at DESC),
    KEY idx_product_rating (product_id, rating)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品评价';

-- ------------------------------------------------------------
-- ② 订单物流轨迹
--    每个订单一条时间轴，按时间正序展示
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_order_logistics;
CREATE TABLE t_order_logistics (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    order_id     BIGINT       NOT NULL,
    order_no     VARCHAR(40)  DEFAULT NULL,
    node         VARCHAR(30)  NOT NULL COMMENT '节点码：created/paid/shipped/transport/delivering/signed/completed',
    title        VARCHAR(50)  NOT NULL COMMENT '节点标题',
    description  VARCHAR(200) DEFAULT NULL COMMENT '描述',
    operator     VARCHAR(50)  DEFAULT NULL COMMENT '操作人',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order_time (order_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单物流轨迹';

-- ------------------------------------------------------------
-- ③ 商品评分冗余字段（避免每次列表都聚合计算）
-- ------------------------------------------------------------
ALTER TABLE t_product
  ADD COLUMN rating_avg   DECIMAL(3,2) DEFAULT NULL COMMENT '平均评分',
  ADD COLUMN rating_count INT          DEFAULT 0     COMMENT '评价数';