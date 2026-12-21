-- ============================================================
-- 限量发售/抽签（Drop）建表脚本
-- 说明：原项目 DropService/DropController 已实现，但 init.sql 中缺少建表语句，
--       新环境部署会直接报 "Table 'tide_mall.t_drop' doesn't exist"。
-- ============================================================
USE tide_mall;

DROP TABLE IF EXISTS t_drop;
CREATE TABLE t_drop (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '发售ID',
    product_id        BIGINT       NOT NULL COMMENT '关联商品ID',
    title             VARCHAR(150) NOT NULL COMMENT '发售标题',
    status            TINYINT      DEFAULT 0 COMMENT '状态 0未开始 1进行中 2已结束',
    start_time        DATETIME     DEFAULT NULL COMMENT '开始时间',
    end_time          DATETIME     DEFAULT NULL COMMENT '结束时间',
    draw_time         DATETIME     DEFAULT NULL COMMENT '开奖时间',
    total_stock       INT          DEFAULT 0 COMMENT '发售数量（中签名额）',
    participant_count INT          DEFAULT 0 COMMENT '参与人数',
    created_at        DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_product (product_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='限量发售表';

DROP TABLE IF EXISTS t_drop_participant;
CREATE TABLE t_drop_participant (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    drop_id    BIGINT   NOT NULL COMMENT '发售ID',
    user_id    BIGINT   NOT NULL COMMENT '用户ID',
    is_winner  TINYINT  DEFAULT 0 COMMENT '是否中签 0否 1是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- 数据库层兜底：同一用户对同一发售只能有一条记录，防止重复参与
    UNIQUE KEY uk_drop_user (drop_id, user_id),
    KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发售参与记录表';

-- ------------------------------------------------------------
-- 示例数据：3 场限量发售
-- ------------------------------------------------------------
INSERT INTO t_drop (id, product_id, title, status, start_time, end_time, draw_time, total_stock, participant_count) VALUES
(1, 1,  '龙鳞刺绣卫衣 · 限量首发', 1, '2026-10-01 10:00:00', '2026-12-31 23:59:59', '2027-01-01 12:00:00', 50, 0),
(2, 5,  '机能工装冲锋衣 · 秋冬限定', 1, '2026-10-10 10:00:00', '2026-12-31 23:59:59', '2027-01-01 12:00:00', 30, 0),
(3, 22, '未来感银色夹克 · 联名款', 0, '2026-11-01 10:00:00', '2026-12-31 23:59:59', '2027-01-02 12:00:00', 20, 0);