-- ============================================================
-- ① 店铺（商家）体系
-- ② 社区升级：支持视频 + 图片下方挂商品
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 店铺表
--   平台商品归属于"品牌店铺"，个人上架商品归属于"个人店铺"
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_shop;
CREATE TABLE t_shop (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    name         VARCHAR(100) NOT NULL COMMENT '店铺名',
    logo         VARCHAR(500) DEFAULT NULL,
    banner       VARCHAR(500) DEFAULT NULL COMMENT '店铺头图',
    description  VARCHAR(500) DEFAULT NULL COMMENT '店铺简介',
    -- 0 品牌旗舰店 / 1 个人卖家店
    shop_type    TINYINT     DEFAULT 0,
    owner_id     BIGINT      DEFAULT NULL COMMENT '个人店主的 user_id',
    -- 统计（冗余，避免每次聚合）
    product_count INT        DEFAULT 0,
    follower_count INT       DEFAULT 0,
    rating_avg   DECIMAL(3,2) DEFAULT NULL,
    -- 经营数据
    founded_year INT         DEFAULT NULL,
    location     VARCHAR(100) DEFAULT NULL COMMENT '所在地',
    status       TINYINT     DEFAULT 1,
    created_at   DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_owner (owner_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺';

-- 商品关联店铺
ALTER TABLE t_product
  ADD COLUMN shop_id BIGINT DEFAULT NULL COMMENT '所属店铺',
  ADD INDEX idx_shop (shop_id);

-- ------------------------------------------------------------
-- 初始化：每个品牌建一个店铺
-- ------------------------------------------------------------
DELETE FROM t_shop;

INSERT INTO t_shop (id, name, logo, banner, description, shop_type, product_count,
                    follower_count, rating_avg, founded_year, location, status)
VALUES
(1, '禾里国潮旗舰店', '/img/1.png', '/img/1.png',
 '专注新国潮设计，把东方美学穿在身上。深耕国潮男装八年，从天猫走向线下。',
 0, 0, 12800, 4.72, 2017, '上海', 1),
(2, 'STREET LAB 街头实验室', '/img/12.png', '/img/12.png',
 '街头文化策源地，联名限定首发阵地。每一件都有态度。',
 0, 0, 8600, 4.65, 2019, '广州', 1),
(3, '机能研究所 TECHWEAR', '/img/10.png', '/img/10.png',
 '为城市生存而设计。防水面料、多口袋结构、可拆卸模块，功能主义者的选择。',
 0, 0, 5400, 4.58, 2020, '深圳', 1),
(4, '日系生活研究所', '/img/13.png', '/img/13.png',
 '无印良品的克制，山本耀司的松弛。日式剪裁，素色系为主。',
 0, 0, 4200, 4.61, 2018, '杭州', 1),
(5, '复古档案馆 VINTAGE', '/img/2.png', '/img/2.png',
 '复刻上世纪 50-90 年代的经典版型，用料讲究，只做原汁原味。',
 0, 0, 6900, 4.70, 2016, '北京', 1),
(6, 'FUTUREFORM 未来形态', '/img/24.png', '/img/24.png',
 '实验性材质与廓形，探索服装的未来可能。',
 0, 0, 3100, 4.44, 2021, '成都', 1);

-- 把平台商品按品牌分配到店铺（brand_id 1-6 对应上面 6 个店铺）
UPDATE t_product SET shop_id = brand_id WHERE seller_type = 0 AND brand_id IS NOT NULL;

-- 没有 brand_id 的兜底到 1 号店铺
UPDATE t_product SET shop_id = 1 WHERE shop_id IS NULL;

-- 同步商品数
UPDATE t_shop s SET s.product_count =
  (SELECT COUNT(*) FROM t_product p WHERE p.shop_id = s.id AND p.status = 1);

-- ------------------------------------------------------------
-- 社区升级：视频与商品挂载
-- ------------------------------------------------------------
ALTER TABLE t_post
  ADD COLUMN media_type VARCHAR(10) DEFAULT 'image' COMMENT 'image / video',
  ADD COLUMN video_url VARCHAR(500) DEFAULT NULL COMMENT '视频地址',
  ADD COLUMN video_cover VARCHAR(500) DEFAULT NULL COMMENT '视频封面图',
  ADD COLUMN aspect_ratio DECIMAL(4,3) DEFAULT 1.000 COMMENT '宽高比，用于瀑布流布局';

-- 图片下方挂的商品（一个动态可挂多个）
DROP TABLE IF EXISTS t_post_product;
CREATE TABLE t_post_product (
    id          BIGINT NOT NULL AUTO_INCREMENT,
    post_id     BIGINT NOT NULL,
    product_id  BIGINT NOT NULL,
    sort_order  INT DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_product (post_id, product_id),
    KEY idx_post (post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态关联商品';

-- 历史动态：把原来的 product_id 迁移到关联表
INSERT IGNORE INTO t_post_product (post_id, product_id, sort_order)
SELECT id, product_id, 0 FROM t_post WHERE product_id IS NOT NULL;

SELECT '店铺数' AS info, COUNT(*) AS cnt FROM t_shop
UNION ALL SELECT '已分配店铺的商品', COUNT(*) FROM t_product WHERE shop_id IS NOT NULL
UNION ALL SELECT '动态总数', COUNT(*) FROM t_post
UNION ALL SELECT '动态挂载商品', COUNT(*) FROM t_post_product;