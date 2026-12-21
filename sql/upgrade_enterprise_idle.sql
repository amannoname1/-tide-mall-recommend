-- ============================================================
-- 企业 / 品牌体系 + 个人闲置审核链路
--
-- 业务模型：
--   企业(角色3) --发布--> 官方商品
--   个人(角色0) --提交闲置--> 待企业审核 --> 通过上架 / 驳回退回
--   企业(角色3) --审核--> 个人提交的闲置物品
--
-- 为什么让企业审核闲置：
--   品牌方最懂自己的货，能快速判断真假和品相，
--   这也是得物/闲鱼验货宝类平台的核心机制。
-- ============================================================

USE tide_mall;

-- ------------------------------------------------------------
-- 1. 企业表：品牌方主体
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_enterprise (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  name           VARCHAR(100) NOT NULL COMMENT '企业名称，如 Jordan',
  short_name     VARCHAR(50)  DEFAULT NULL COMMENT '简称',
  logo           VARCHAR(500) DEFAULT NULL,
  brand_tag      VARCHAR(50)  DEFAULT NULL COMMENT '品牌标签',
  description    VARCHAR(500) DEFAULT NULL,
  main_category  VARCHAR(50)  DEFAULT NULL COMMENT '主营分类',
  verify_enabled TINYINT DEFAULT 1 COMMENT '是否开启闲置审核业务',
  status         TINYINT DEFAULT 1 COMMENT '1正常 0停用',
  created_at     DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业/品牌方';

-- ------------------------------------------------------------
-- 2. 个人闲置审核表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_idle_audit (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id         BIGINT NOT NULL COMMENT '提交人',
  enterprise_id   BIGINT NOT NULL COMMENT '受理企业',
  title           VARCHAR(100) NOT NULL COMMENT '物品名称',
  category        VARCHAR(50)  DEFAULT NULL,
  brand_name      VARCHAR(50)  DEFAULT NULL COMMENT '品牌',
  style_tag       VARCHAR(20)  DEFAULT NULL,
  condition_level VARCHAR(20) DEFAULT '九成新' COMMENT '成色',
  price           DECIMAL(10,2) NOT NULL COMMENT '期望售价',
  quantity        INT DEFAULT 1,
  images          VARCHAR(1000) DEFAULT NULL,
  description     VARCHAR(1000) DEFAULT NULL,
  status          TINYINT DEFAULT 0
    COMMENT '0待审核 1已通过 2已驳回 3已撤回',
  audit_remark    VARCHAR(300) DEFAULT NULL,
  audited_by      BIGINT DEFAULT NULL,
  audited_at      DATETIME DEFAULT NULL,
  product_id      BIGINT DEFAULT NULL COMMENT '通过后创建的商品id',
  created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id, status),
  KEY idx_ent (enterprise_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人闲置物品审核';

-- ------------------------------------------------------------
-- 3. 降价提醒表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_price_watch (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id        BIGINT NOT NULL,
  product_id     BIGINT NOT NULL,
  start_price    DECIMAL(10,2) NOT NULL COMMENT '关注时价格',
  target_price   DECIMAL(10,2) DEFAULT NULL COMMENT '期望价格',
  notify_enabled TINYINT DEFAULT 1,
  created_at     DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_product (user_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='降价提醒';

-- ------------------------------------------------------------
-- 4. 条件加字段（MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS）
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_col_if_missing;
DELIMITER $$
CREATE PROCEDURE add_col_if_missing(
  IN p_table VARCHAR(64), IN p_col VARCHAR(64), IN p_def TEXT)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_col
  ) THEN
    SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
    PREPARE stmt FROM @ddl;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$
DELIMITER ;

CALL add_col_if_missing('t_user', 'enterprise_id', 'BIGINT DEFAULT NULL COMMENT ''企业账号所属企业''');
CALL add_col_if_missing('t_shop', 'enterprise_id', 'BIGINT DEFAULT NULL COMMENT ''所属企业''');
CALL add_col_if_missing('t_product', 'enterprise_id', 'BIGINT DEFAULT NULL COMMENT ''归属企业''');
CALL add_col_if_missing('t_product', 'source_type', 'TINYINT DEFAULT 0 COMMENT ''0官方 1个人闲置''');

DROP PROCEDURE IF EXISTS add_col_if_missing;

-- 角色注释更新
ALTER TABLE t_user MODIFY COLUMN role TINYINT DEFAULT 0
  COMMENT '0普通用户 1管理员 2商家 3企业(品牌方)';

-- ------------------------------------------------------------
-- 5. 初始化企业数据
-- ------------------------------------------------------------
INSERT INTO t_enterprise (id, name, short_name, brand_tag, description, main_category, logo)
VALUES
 (1, 'Nike',        'NKE', '运动',   '美国运动品牌，主营运动鞋服', '鞋履', '/img/look/1183266.jpg'),
 (2, 'Jordan',      'AJ',  '篮球',   '耐克旗下篮球子品牌',         '鞋履', '/img/look/1681010.jpg'),
 (3, 'Adidas',      'ADS', '运动',   '德国运动品牌，三条纹经典',   '鞋履', '/img/look/6311393.jpg'),
 (4, 'Levi''s',     'LEV', '丹宁',   '美国牛仔品牌，1873年创立',   '裤装', '/img/look/1040945.jpg'),
 (5, 'Uniqlo',      'UQ',  '基础款', '日本快时尚品牌，基础百搭',   '上衣', '/img/look/1040880.jpg'),
 (6, 'Carhartt',    'CRT', '工装',   '美国工装品牌，耐磨耐穿',     '上衣', '/img/look/2896845.jpg'),
 (7, 'Ray-Ban',     'RB',  '眼镜',   '美国眼镜品牌，经典款',       '配饰', '/img/look/2884884.jpg'),
 (8, 'New Balance', 'NB',  '复古',   '美国运动品牌，复古跑鞋',     '鞋履', '/img/look/2887766.jpg')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 企业账号（密码 123456，BCrypt 加密），role=3
INSERT IGNORE INTO t_user (username, password, role, nickname, phone, enterprise_id, created_at)
VALUES
 ('nike',       '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Nike 官方',         '13700000001', 1, NOW()),
 ('jordan',     '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Jordan 官方',       '13700000002', 2, NOW()),
 ('adidas',     '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Adidas 官方',       '13700000003', 3, NOW()),
 ('levis',      '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Levi''s 官方',      '13700000004', 4, NOW()),
 ('uniqlo',     '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Uniqlo 官方',       '13700000005', 5, NOW()),
 ('carhartt',   '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Carhartt 官方',     '13700000006', 6, NOW()),
 ('rayban',     '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'Ray-Ban 官方',      '13700000007', 7, NOW()),
 ('newbalance', '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', 3, 'New Balance 官方',  '13700000008', 8, NOW());

UPDATE t_user SET role = 3 WHERE enterprise_id IS NOT NULL;

SELECT '企业数' AS item, COUNT(*) AS cnt FROM t_enterprise
UNION ALL SELECT '企业账号数', COUNT(*) FROM t_user WHERE role = 3;