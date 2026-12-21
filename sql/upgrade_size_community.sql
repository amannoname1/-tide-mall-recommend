-- ============================================================
-- ① 尺码助手   ② 晒物社区   ③ 数据看板（复用已有表）
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- ① 商品尺码表
--    潮牌最痛的点就是尺码不准，这里为每个商品维护尺码规格。
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_product_size;
CREATE TABLE t_product_size (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    product_id  BIGINT      NOT NULL,
    size_label  VARCHAR(10) NOT NULL COMMENT '尺码标签：S/M/L/XL/2XL…',
    sort_order  INT         DEFAULT 0 COMMENT '排序，越小越靠前',
    -- 规格：上衣看胸围/衣长/肩宽，裤子看腰围/臀围/裤长
    chest       INT         DEFAULT NULL COMMENT '胸围(cm)',
    waist       INT         DEFAULT NULL COMMENT '腰围(cm)',
    hip         INT         DEFAULT NULL COMMENT '臀围(cm)',
    length      INT         DEFAULT NULL COMMENT '衣长/裤长(cm)',
    shoulder    INT         DEFAULT NULL COMMENT '肩宽(cm)',
    height_min  INT         DEFAULT NULL COMMENT '建议身高下限(cm)',
    height_max  INT         DEFAULT NULL COMMENT '建议身高上限(cm)',
    weight_min  INT         DEFAULT NULL COMMENT '建议体重下限(kg)',
    weight_max  INT         DEFAULT NULL COMMENT '建议体重上限(kg)',
    stock       INT         DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_size (product_id, size_label),
    KEY idx_product (product_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品尺码表';

-- ------------------------------------------------------------
-- ② 用户身体数据（用于尺码推荐）
-- ------------------------------------------------------------
ALTER TABLE t_user
  ADD COLUMN height INT DEFAULT NULL COMMENT '身高(cm)',
  ADD COLUMN weight INT DEFAULT NULL COMMENT '体重(kg)',
  ADD COLUMN body_type VARCHAR(20) DEFAULT NULL COMMENT '体型：偏瘦/标准/偏壮';

-- ------------------------------------------------------------
-- ③ 晒物社区
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_post;
CREATE TABLE t_post (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    -- 关联商品（可空：允许纯穿搭分享）
    product_id  BIGINT      DEFAULT NULL,
    title       VARCHAR(100) DEFAULT NULL,
    content     VARCHAR(2000) NOT NULL,
    images      VARCHAR(1000) DEFAULT NULL COMMENT '图片URL，逗号分隔',
    style_tag   VARCHAR(20)  DEFAULT NULL,
    -- 互动统计（冗余，避免每次聚合）
    like_count  INT         DEFAULT 0,
    comment_count INT       DEFAULT 0,
    view_count  INT         DEFAULT 0,
    status      TINYINT     DEFAULT 1 COMMENT '1正常 0隐藏',
    created_at  DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status_time (status, created_at DESC),
    KEY idx_user (user_id),
    KEY idx_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='晒物动态';

DROP TABLE IF EXISTS t_post_like;
CREATE TABLE t_post_like (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    post_id     BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_user (post_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态点赞';

DROP TABLE IF EXISTS t_post_comment;
CREATE TABLE t_post_comment (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    post_id     BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    content     VARCHAR(500) NOT NULL,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_time (post_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态评论';

-- ------------------------------------------------------------
-- ④ 为现有商品生成尺码数据
--    按品类区分规格：上衣 / 裤装 / 鞋履 / 配饰
-- ------------------------------------------------------------
DELETE FROM t_product_size;

-- 上衣类（S-XL，5 个尺码）
INSERT INTO t_product_size
  (product_id, size_label, sort_order, chest, length, shoulder, height_min, height_max, weight_min, weight_max, stock)
SELECT p.id, s.label, s.ord,
       s.chest + (p.id % 3),
       s.length,
       s.shoulder,
       s.hmin, s.hmax, s.wmin, s.wmax,
       GREATEST(FLOOR(p.stock / 5), 1)
FROM t_product p
CROSS JOIN (
  SELECT 'S'  AS label, 1 AS ord, 96  AS chest, 66 AS length, 42 AS shoulder, 155 AS hmin, 165 AS hmax, 45 AS wmin, 55 AS wmax
  UNION ALL SELECT 'M',  2, 102, 68, 44, 163, 172, 53, 63
  UNION ALL SELECT 'L',  3, 108, 70, 46, 170, 178, 61, 72
  UNION ALL SELECT 'XL', 4, 114, 72, 48, 176, 185, 70, 82
  UNION ALL SELECT '2XL',5, 120, 74, 50, 183, 195, 80, 95
) s
WHERE p.category = '上衣' AND p.status = 1;

-- 裤装类（腰围为主）
INSERT INTO t_product_size
  (product_id, size_label, sort_order, waist, hip, length, height_min, height_max, weight_min, weight_max, stock)
SELECT p.id, s.label, s.ord,
       s.waist, s.hip, s.length,
       s.hmin, s.hmax, s.wmin, s.wmax,
       GREATEST(FLOOR(p.stock / 5), 1)
FROM t_product p
CROSS JOIN (
  SELECT '28' AS label, 1 AS ord, 72 AS waist, 92 AS hip, 100 AS length, 160 AS hmin, 170 AS hmax, 45 AS wmin, 58 AS wmax
  UNION ALL SELECT '30', 2, 76, 96, 102, 165, 175, 53, 66
  UNION ALL SELECT '32', 3, 80, 100, 104, 170, 180, 61, 75
  UNION ALL SELECT '34', 4, 85, 104, 106, 175, 185, 70, 85
  UNION ALL SELECT '36', 5, 90, 108, 108, 180, 195, 80, 98
) s
WHERE p.category = '裤装' AND p.status = 1;

-- 鞋履类（欧码）
INSERT INTO t_product_size
  (product_id, size_label, sort_order, length, stock)
SELECT p.id, s.label, s.ord, s.length, GREATEST(FLOOR(p.stock / 6), 1)
FROM t_product p
CROSS JOIN (
  SELECT '39' AS label, 1 AS ord, 245 AS length
  UNION ALL SELECT '40', 2, 250
  UNION ALL SELECT '41', 3, 255
  UNION ALL SELECT '42', 4, 260
  UNION ALL SELECT '43', 5, 270
  UNION ALL SELECT '44', 6, 280
) s
WHERE p.category = '鞋履' AND p.status = 1;

-- 配饰类（均码）
INSERT INTO t_product_size (product_id, size_label, sort_order, stock)
SELECT p.id, '均码', 1, GREATEST(p.stock, 1)
FROM t_product p
WHERE p.category = '配饰' AND p.status = 1;

-- ------------------------------------------------------------
-- ⑤ 给演示用户补充身体数据（尺码推荐需要）
-- ------------------------------------------------------------
UPDATE t_user SET height = 175, weight = 68, body_type = '标准' WHERE username = 'zhang' AND height IS NULL;
UPDATE t_user SET height = 162, weight = 52, body_type = '偏瘦' WHERE username = 'li'    AND height IS NULL;
UPDATE t_user SET height = 180, weight = 85, body_type = '偏壮' WHERE username = 'man'   AND height IS NULL;
UPDATE t_user SET height = 172, weight = 60, body_type = '标准' WHERE username = 'lin'   AND height IS NULL;
UPDATE t_user SET height = 178, weight = 72, body_type = '标准' WHERE username = 'wang'  AND height IS NULL;
UPDATE t_user SET height = 165, weight = 50, body_type = '偏瘦' WHERE username = 'chen'  AND height IS NULL;
UPDATE t_user SET height = 183, weight = 78, body_type = '偏壮' WHERE username = 'zhao'  AND height IS NULL;

SELECT '尺码数据' AS info, COUNT(*) AS cnt FROM t_product_size
UNION ALL SELECT '有尺码的商品', COUNT(DISTINCT product_id) FROM t_product_size
UNION ALL SELECT '有身体数据的用户', COUNT(*) FROM t_user WHERE height IS NOT NULL;