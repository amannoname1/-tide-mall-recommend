-- ============================================================
-- 角色分层：管理员 → 商家 → 用户
--   ① 商家角色（role=2）
--   ② 收货地址
--   ③ 订单审核流（商家接单后才能发货）
--   ④ 商家活动 / 商家优惠券
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- ① 店铺归属商家：给店铺绑定一个商家账号
-- ------------------------------------------------------------
ALTER TABLE t_shop
  ADD COLUMN owner_name VARCHAR(50) DEFAULT NULL COMMENT '店主显示名',
  ADD COLUMN contact_phone VARCHAR(20) DEFAULT NULL COMMENT '联系电话';

-- 为每个店铺建一个商家账号（role=2），用户名 shop1..shop6
-- 密码与现有测试账号一致（123456 的 BCrypt）
SET @pwd = (SELECT password FROM t_user WHERE username = 'zhang' LIMIT 1);

INSERT IGNORE INTO t_user (username, password, nickname, phone, gender, balance, role, created_at)
VALUES
('shop1', @pwd, '禾里国潮', '13900000001', 1, 0, 2, NOW()),
('shop2', @pwd, 'STREET LAB', '13900000002', 1, 0, 2, NOW()),
('shop3', @pwd, '机能研究所', '13900000003', 1, 0, 2, NOW()),
('shop4', @pwd, '日系生活研究所', '13900000004', 1, 0, 2, NOW()),
('shop5', @pwd, '复古档案馆', '13900000005', 1, 0, 2, NOW()),
('shop6', @pwd, '未来形态', '13900000006', 1, 0, 2, NOW());

-- 把商家账号绑定到对应店铺
UPDATE t_shop s
  JOIN t_user u ON u.username = CONCAT('shop', s.id)
SET s.owner_id = u.id,
    s.owner_name = u.nickname
WHERE s.shop_type = 0;

-- ------------------------------------------------------------
-- ② 收货地址
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_address;
CREATE TABLE t_address (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    receiver    VARCHAR(50) NOT NULL COMMENT '收货人',
    phone       VARCHAR(20) NOT NULL,
    province    VARCHAR(50) NOT NULL,
    city        VARCHAR(50) NOT NULL,
    district    VARCHAR(50) NOT NULL,
    detail      VARCHAR(200) NOT NULL COMMENT '详细地址',
    is_default  TINYINT     DEFAULT 0 COMMENT '1默认地址',
    created_at  DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id, is_default DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收货地址';

-- 订单记录收货信息快照
ALTER TABLE t_order
  ADD COLUMN receiver_name   VARCHAR(50)  DEFAULT NULL,
  ADD COLUMN receiver_phone  VARCHAR(20)  DEFAULT NULL,
  ADD COLUMN receiver_addr   VARCHAR(300) DEFAULT NULL,
  ADD COLUMN buyer_remark    VARCHAR(200) DEFAULT NULL COMMENT '买家留言',
  ADD COLUMN audit_status    TINYINT      DEFAULT 0 COMMENT '0待商家审核 1商家已接单 2商家拒单',
  ADD COLUMN audit_remark    VARCHAR(200) DEFAULT NULL COMMENT '商家审核备注',
  ADD COLUMN audited_at      DATETIME     DEFAULT NULL;

-- 已有订单视为已审核通过（历史数据不应卡在待审核）
UPDATE t_order SET audit_status = 1 WHERE audit_status = 0 AND status >= 1;

-- ------------------------------------------------------------
-- ④ 商家优惠券：券模板增加发放方
-- ------------------------------------------------------------
ALTER TABLE t_coupon_template
  ADD COLUMN issuer_type TINYINT DEFAULT 0 COMMENT '0平台 1商家',
  ADD COLUMN shop_id     BIGINT  DEFAULT NULL COMMENT '发放店铺',
  ADD INDEX idx_shop (shop_id);

-- ------------------------------------------------------------
-- ⑤ 商家活动（限量发售由商家发起）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_shop_activity;
CREATE TABLE t_shop_activity (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    shop_id     BIGINT      NOT NULL,
    title       VARCHAR(100) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    -- activity 普通活动 / drop 限量抽签
    act_type    VARCHAR(20) DEFAULT 'activity',
    product_id  BIGINT      DEFAULT NULL,
    start_at    DATETIME    DEFAULT NULL,
    end_at      DATETIME    DEFAULT NULL,
    -- 限量发售用
    total_qty   INT         DEFAULT 0,
    joined_qty  INT         DEFAULT 0,
    cover       VARCHAR(500) DEFAULT NULL,
    status      TINYINT     DEFAULT 1 COMMENT '1进行中 0已结束',
    created_at  DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_shop (shop_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家活动';

SELECT '商家账号数' AS info, COUNT(*) AS cnt FROM t_user WHERE role = 2
UNION ALL SELECT '已绑定商家的店铺', COUNT(*) FROM t_shop WHERE owner_id IS NOT NULL
UNION ALL SELECT '地址表', COUNT(*) FROM t_address;