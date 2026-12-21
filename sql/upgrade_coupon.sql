-- ============================================================
-- 优惠券系统
-- ------------------------------------------------------------
-- 设计分两层，这是电商优惠券的标准做法：
--   ① t_coupon_template  券模板（活动配置，管理员维护）
--   ② t_user_coupon      用户券包（领取记录，含使用状态）
-- 下单时把 user_coupon 标记为已使用，并记录到订单上。
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- ① 券模板
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_coupon_template;
CREATE TABLE t_coupon_template (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(60)  NOT NULL COMMENT '券名称，如"满299减50"',
    type          TINYINT      NOT NULL DEFAULT 1 COMMENT '1满减 2折扣',
    threshold     DECIMAL(10,2) DEFAULT 0    COMMENT '使用门槛（订单满多少可用）',
    amount        DECIMAL(10,2) DEFAULT 0    COMMENT '减免金额（type=1）',
    discount      DECIMAL(3,2)  DEFAULT NULL COMMENT '折扣率（type=2，如0.85 = 85折）',
    max_discount  DECIMAL(10,2) DEFAULT NULL COMMENT '折扣上限（type=2时生效）',
    -- 发放控制
    total_count   INT          DEFAULT 0     COMMENT '发行总量，0表示不限',
    issued_count  INT          DEFAULT 0     COMMENT '已领取数量',
    limit_per_user INT         DEFAULT 1     COMMENT '每人限领张数',
    -- 有效期
    valid_days    INT          DEFAULT 7     COMMENT '领取后有效天数',
    start_at      DATETIME     DEFAULT NULL  COMMENT '活动开始时间',
    end_at        DATETIME     DEFAULT NULL  COMMENT '活动结束时间',
    -- 适用风格（空表示全场通用）
    style_scope   VARCHAR(60)  DEFAULT NULL  COMMENT '限定风格，逗号分隔，空=全场',
    status        TINYINT      DEFAULT 1     COMMENT '1启用 0停用',
    description   VARCHAR(200) DEFAULT NULL,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券模板';

-- ------------------------------------------------------------
-- ② 用户券包
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_user_coupon;
CREATE TABLE t_user_coupon (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    template_id   BIGINT       NOT NULL,
    -- 冗余券面信息：券模板可能被修改，但已领的券应以领取时的面额为准
    name          VARCHAR(60)  NOT NULL,
    type          TINYINT      NOT NULL DEFAULT 1,
    threshold     DECIMAL(10,2) DEFAULT 0,
    amount        DECIMAL(10,2) DEFAULT 0,
    discount      DECIMAL(3,2)  DEFAULT NULL,
    max_discount  DECIMAL(10,2) DEFAULT NULL,
    style_scope   VARCHAR(60)  DEFAULT NULL,
    -- 状态：0未使用 1已使用 2已过期
    status        TINYINT      DEFAULT 0,
    start_at      DATETIME     NOT NULL COMMENT '生效时间',
    expire_at     DATETIME     NOT NULL COMMENT '过期时间',
    used_at       DATETIME     DEFAULT NULL,
    order_id      BIGINT       DEFAULT NULL COMMENT '使用此券的订单',
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_status (user_id, status, expire_at),
    KEY idx_template (template_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户券包';

-- ------------------------------------------------------------
-- ③ 订单增加优惠券相关字段
-- ------------------------------------------------------------
ALTER TABLE t_order
  ADD COLUMN origin_amount DECIMAL(10,2) DEFAULT NULL COMMENT '优惠前金额',
  ADD COLUMN discount_amount DECIMAL(10,2) DEFAULT 0 COMMENT '优惠金额',
  ADD COLUMN user_coupon_id BIGINT DEFAULT NULL COMMENT '使用的用户券ID';

-- ------------------------------------------------------------
-- ④ 预置几档典型券
-- ------------------------------------------------------------
DELETE FROM t_coupon_template;
INSERT INTO t_coupon_template
  (name, type, threshold, amount, total_count, issued_count, limit_per_user, valid_days,
   start_at, end_at, style_scope, status, description)
VALUES
  ('新人专享 · 满99减20', 1, 99.00, 20.00, 1000, 0, 1, 30,
   NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), NULL, 1, '新用户首单可用，全场通用'),
  ('国潮节 · 满199减40', 1, 199.00, 40.00, 500, 0, 2, 15,
   NOW(), DATE_ADD(NOW(), INTERVAL 60 DAY), '国潮', 1, '国潮系列专享'),
  ('街头潮流 · 满299减60', 1, 299.00, 60.00, 300, 0, 1, 15,
   NOW(), DATE_ADD(NOW(), INTERVAL 45 DAY), '街头', 1, '街头风格商品可用'),
  ('全场通用 · 满499减100', 1, 499.00, 100.00, 200, 0, 1, 20,
   NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), NULL, 1, '大额满减，叠加不与其他券同享'),
  ('限时85折券', 2, 0.00, 0, 150, 0, 1, 7,
   NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), NULL, 1, '全场85折，最高减50元'),
  ('周末特惠 · 满399减80', 1, 399.00, 80.00, 400, 0, 1, 10,
   NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), NULL, 1, '周末限时，全场通用');

-- 折扣券补上折扣率与上限
UPDATE t_coupon_template SET discount = 0.85, max_discount = 50.00 WHERE type = 2;

SELECT id, name, type, threshold, amount, discount, style_scope FROM t_coupon_template;