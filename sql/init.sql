-- ============================================================
-- 潮牌电商推荐系统 数据库初始化脚本
-- 数据库: tide_mall  (MySQL 8.0)
-- 使用 DataGrip 或 mysql 命令行执行本脚本
-- ============================================================
CREATE DATABASE IF NOT EXISTS tide_mall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE tide_mall;

-- ------------------------------------------------------------
-- 1. 用户表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(50)  NOT NULL COMMENT '用户名',
    password      VARCHAR(100) NOT NULL COMMENT '密码(BCrypt)',
    nickname      VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    avatar        VARCHAR(255) DEFAULT NULL COMMENT '头像',
    phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    gender        TINYINT      DEFAULT 0 COMMENT '性别 0未知 1男 2女',
    style_tags    VARCHAR(255) DEFAULT NULL COMMENT '偏好风格标签，逗号分隔',
      balance       DECIMAL(10,2) NOT NULL DEFAULT 10000.00 COMMENT '账户余额',
    role          TINYINT      DEFAULT 0 COMMENT '角色 0普通用户 1管理员',
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB COMMENT='用户表';

-- ------------------------------------------------------------
-- 2. 品牌表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_brand;
CREATE TABLE t_brand (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '品牌ID',
    name        VARCHAR(100) NOT NULL COMMENT '品牌名称',
    category    VARCHAR(50)  DEFAULT NULL COMMENT '品牌风格分类(国潮/街头/机能/日系/复古)',
    description VARCHAR(500) DEFAULT NULL COMMENT '品牌简介',
    logo        VARCHAR(255) DEFAULT NULL COMMENT '品牌Logo',
    PRIMARY KEY (id)
) ENGINE=InnoDB COMMENT='品牌表';

-- ------------------------------------------------------------
-- 3. 商品表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_product;
CREATE TABLE t_product (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '商品ID',
    brand_id      BIGINT        DEFAULT NULL COMMENT '品牌ID',
    name          VARCHAR(150)  NOT NULL COMMENT '商品名称',
    subtitle      VARCHAR(300)  DEFAULT NULL COMMENT '商品副标题',
    style_tag     VARCHAR(50)   DEFAULT NULL COMMENT '风格标签(国潮/街头/机能/日系/复古/极简)',
    category      VARCHAR(50)   DEFAULT NULL COMMENT '品类(上衣/裤装/鞋履/配饰)',
    price         DECIMAL(10,2) DEFAULT 0 COMMENT '价格',
    original_price DECIMAL(10,2) DEFAULT 0 COMMENT '原价',
    stock         INT           DEFAULT 0 COMMENT '库存',
    sales         INT           DEFAULT 0 COMMENT '销量',
    image         VARCHAR(500)  DEFAULT NULL COMMENT '商品图片',
    description   TEXT COMMENT '商品描述',
    is_hot        TINYINT       DEFAULT 0 COMMENT '是否热门 0否 1是',
    status        TINYINT       DEFAULT 1 COMMENT '状态 0下架 1上架',
    created_at    DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_brand (brand_id),
    KEY idx_style (style_tag)
) ENGINE=InnoDB COMMENT='商品表';

-- ------------------------------------------------------------
-- 4. 用户收藏表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_user_favorite;
CREATE TABLE t_user_favorite (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL COMMENT '用户ID',
    product_id BIGINT   NOT NULL COMMENT '商品ID',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_product (user_id, product_id)
) ENGINE=InnoDB COMMENT='用户收藏表';

-- ------------------------------------------------------------
-- 5. 购物车表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_cart_item;
CREATE TABLE t_cart_item (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL COMMENT '用户ID',
    product_id BIGINT   NOT NULL COMMENT '商品ID',
    quantity   INT      DEFAULT 1 COMMENT '数量',
    selected   TINYINT  DEFAULT 1 COMMENT '是否选中 0否 1是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE=InnoDB COMMENT='购物车表';

-- ------------------------------------------------------------
-- 6. 订单表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_order;
CREATE TABLE t_order (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    order_no     VARCHAR(40)   NOT NULL COMMENT '订单号',
    user_id      BIGINT        NOT NULL COMMENT '用户ID',
    total_amount DECIMAL(10,2) DEFAULT 0 COMMENT '订单总金额',
    status       TINYINT       DEFAULT 0 COMMENT '状态 0待付款 1已付款 2已发货 3已完成 4已取消',
    created_at   DATETIME      DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user (user_id)
) ENGINE=InnoDB COMMENT='订单表';

-- ------------------------------------------------------------
-- 7. 订单明细表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_order_item;
CREATE TABLE t_order_item (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    order_id     BIGINT        NOT NULL COMMENT '订单ID',
    product_id   BIGINT        NOT NULL COMMENT '商品ID',
    product_name VARCHAR(150)  DEFAULT NULL COMMENT '商品名称',
    price        DECIMAL(10,2) DEFAULT 0 COMMENT '成交单价',
    quantity     INT           DEFAULT 1 COMMENT '数量',
    PRIMARY KEY (id),
    KEY idx_order (order_id)
) ENGINE=InnoDB COMMENT='订单明细表';

-- ------------------------------------------------------------
-- 8. 用户行为表（浏览/收藏/加购/购买）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_user_behavior;
CREATE TABLE t_user_behavior (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    user_id       BIGINT      NOT NULL COMMENT '用户ID',
    product_id    BIGINT      NOT NULL COMMENT '商品ID',
    behavior_type VARCHAR(20) NOT NULL COMMENT '行为类型 browse/favorite/cart/purchase',
    created_at    DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id),
    KEY idx_product (product_id)
) ENGINE=InnoDB COMMENT='用户行为表';

-- ============================================================
-- 示例数据
-- ============================================================
-- 用户(密码均为123456, BCrypt)
INSERT INTO t_user (id, username, password, nickname, phone, gender, style_tags, role) VALUES
(1, 'admin', '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', '平台管理员', '13800000001', 1, '国潮,街头', 1),
(2, 'zhang', '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', '小张', '13800000002', 1, '国潮,街头,机能', 0),
(3, 'li',    '$2b$12$0Zylatyms2DkfscM1ve0uOQCCjbixkOW5GL169Wt2zoWC/IhHLFrS', '小李', '13800000003', 2, '日系,极简', 0);

-- 品牌
INSERT INTO t_brand (id, name, category, description) VALUES
(1, '禾里国潮', '国潮', '将东方元素融入现代街头设计的新锐国潮品牌'),
(2, 'STREETLINE', '街头', '主打美式街头文化的潮流服饰品牌'),
(3, '机能公园', '机能', '以机能面料与模块化设计为核心的户外潮流品牌'),
(4, '和风手作', '日系', '日式简约风格的手作质感服饰品牌'),
(5, '复古工坊', '复古', '复刻经典版型的复古风格品牌'),
(6, '像素实验室', '未来感', '科技感与未来主义风格的潮流品牌'),
(7, '山海潮', '国潮', '山海经文化主题的国潮品牌'),
(8, '极简主义', '极简', '纯粹极简的高级质感品牌');

-- 商品
-- 图片说明：使用项目内置的本地图片 /img/{id}.png（由 generate_product_images.py 生成）。
-- 原实现使用 picsum.photos 随机图，存在两个问题：内网/断网环境加载失败，
-- 且返回的是风景、建筑等随机照片，与"潮牌服饰"完全不符，影响演示效果。
INSERT INTO t_product (id, brand_id, name, subtitle, style_tag, category, price, original_price, stock, sales, image, description, is_hot, status) VALUES
(1, 1, '龙鳞刺绣卫衣', '龙鳞纹样立体刺绣 重磅棉', '国潮', '上衣', 299.00, 399.00, 500, 1200, '/img/1.png', '250g重磅纯棉，龙鳞图腾立体刺绣，国潮必入', 1, 1),
(2, 1, '山水泼墨T恤', '泼墨印花 宽松落肩', '国潮', '上衣', 129.00, 159.00, 800, 2300, '/img/2.png', '水墨泼染印花，透气纯棉，日常百搭', 1, 1),
(3, 2, '涂鸦字母连帽卫衣', '复古涂鸦 加绒加厚', '街头', '上衣', 259.00, 329.00, 600, 1800, '/img/3.png', '美式街头涂鸦字母，加绒保暖', 1, 1),
(4, 2, '破洞直筒牛仔裤', '水洗做旧 破洞设计', '街头', '裤装', 219.00, 269.00, 400, 950, '/img/4.png', '水洗做旧工艺，直筒版型，街头感十足', 0, 1),
(5, 3, '机能工装冲锋衣', '三防面料 多口袋', '机能', '上衣', 599.00, 799.00, 200, 560, '/img/5.png', '防泼水防风面料，模块化多口袋设计', 1, 1),
(6, 3, '机能束脚工装裤', '弹力面料 多口袋', '机能', '裤装', 329.00, 399.00, 350, 780, '/img/6.png', '弹力梭织面料，束脚设计，户外机能风', 0, 1),
(7, 4, '日系棉麻衬衫', '棉麻混纺 宽松版型', '日系', '上衣', 199.00, 259.00, 450, 690, '/img/7.png', '棉麻混纺，宽松舒适，日系文艺风', 0, 1),
(8, 4, '日系水洗阔腿裤', '水洗棉 阔腿剪裁', '日系', '裤装', 239.00, 299.00, 300, 520, '/img/8.png', '水洗棉面料，阔腿剪裁，慵懒日系', 0, 1),
(9, 5, '复古学院风针织开衫', '复古针织 撞色边', '复古', '上衣', 269.00, 349.00, 280, 430, '/img/9.png', '复古学院风，撞色织带，经典耐穿', 0, 1),
(10, 5, '复古高腰直筒裤', '复古蓝水洗 高腰', '复古', '裤装', 199.00, 249.00, 380, 610, '/img/10.png', '复古蓝水洗，高腰直筒，显腿长', 0, 1),
(11, 6, '像素印花短袖', '像素风印花 重磅面料', '未来感', '上衣', 149.00, 179.00, 500, 880, '/img/11.png', '像素风格印花，重磅面料挺括有型', 0, 1),
(12, 6, '反光机能马甲', '反光条 轻量设计', '未来感', '配饰', 399.00, 499.00, 150, 320, '/img/12.png', '夜间反光条，轻量化设计，未来机能感', 1, 1),
(13, 7, '山海经神兽印花T恤', '神兽图腾 重磅棉', '国潮', '上衣', 139.00, 169.00, 600, 1500, '/img/13.png', '山海经神兽图腾印花，国潮文化表达', 1, 1),
(14, 7, '祥云刺绣棒球帽', '祥云刺绣 可调节', '国潮', '配饰', 99.00, 129.00, 700, 2100, '/img/14.png', '祥云纹刺绣，可调节帽围，国潮配饰', 1, 1),
(15, 8, '极简纯色重磅T恤', '重磅棉 极简剪裁', '极简', '上衣', 119.00, 149.00, 900, 2600, '/img/15.png', '300g重磅棉，极简剪裁，高级质感', 1, 1),
(16, 8, '极简宽松西裤', '垂感面料 无褶设计', '极简', '裤装', 259.00, 319.00, 320, 700, '/img/16.png', '垂感西装面料，无褶设计，极简通勤', 0, 1),
(17, 1, '国潮盘扣衬衫', '盘扣细节 改良中式', '国潮', '上衣', 289.00, 369.00, 260, 480, '/img/17.png', '改良中式盘扣，国潮新中式风', 0, 1),
(18, 2, '街头印花短裤', '宽松五分 泼墨印花', '街头', '裤装', 169.00, 209.00, 420, 750, '/img/18.png', '宽松五分裤，泼墨印花，街头夏日', 0, 1),
(19, 3, '机能腰包', '防泼水 大容量', '机能', '配饰', 159.00, 199.00, 500, 1100, '/img/19.png', '防泼水尼龙，大容量多隔层，机能穿搭必备', 1, 1),
(20, 4, '日系渔夫帽', '棉质 可折叠', '日系', '配饰', 89.00, 119.00, 600, 1300, '/img/20.png', '纯棉材质，可折叠便携，日系慵懒风', 0, 1),
(21, 5, '复古灯芯绒衬衫', '灯芯绒 复古格纹', '复古', '上衣', 249.00, 309.00, 300, 520, '/img/21.png', '灯芯绒面料，复古格纹，秋冬必备', 0, 1),
(22, 6, '未来感银色夹克', '金属质感 PU面料', '未来感', '上衣', 459.00, 599.00, 180, 350, '/img/22.png', '金属光泽PU面料，未来感设计', 0, 1),
(23, 7, '国潮帆布鞋', '原创印花 硫化工艺', '国潮', '鞋履', 179.00, 229.00, 550, 1600, '/img/23.png', '原创图腾印花，硫化工艺鞋底，国潮经典', 1, 1),
(24, 8, '极简小白鞋', '头层牛皮 极简设计', '极简', '鞋履', 349.00, 429.00, 260, 620, '/img/24.png', '头层牛皮，极简设计，百搭通勤', 0, 1);

-- 用户行为(用户2和3的浏览/收藏/购买行为，供推荐算法使用)
INSERT INTO t_user_behavior (user_id, product_id, behavior_type, created_at) VALUES
(2, 1, 'browse', '2026-08-01 10:00:00'), (2, 1, 'favorite', '2026-08-01 10:05:00'),
(2, 3, 'browse', '2026-08-02 11:00:00'), (2, 5, 'browse', '2026-08-03 12:00:00'),
(2, 13, 'browse', '2026-08-04 13:00:00'), (2, 13, 'cart', '2026-08-04 13:30:00'),
(2, 2, 'purchase', '2026-08-05 14:00:00'), (2, 14, 'purchase', '2026-08-06 15:00:00'),
(2, 23, 'purchase', '2026-08-08 16:00:00'), (2, 19, 'cart', '2026-08-09 17:00:00'),
(3, 7, 'browse', '2026-08-02 10:00:00'), (3, 7, 'favorite', '2026-08-02 10:10:00'),
(3, 8, 'browse', '2026-08-03 11:00:00'), (3, 15, 'browse', '2026-08-05 12:00:00'),
(3, 16, 'browse', '2026-08-06 13:00:00'), (3, 24, 'browse', '2026-08-07 14:00:00'),
(3, 15, 'purchase', '2026-08-09 15:00:00'), (3, 20, 'cart', '2026-08-10 16:00:00');

-- 收藏
INSERT INTO t_user_favorite (user_id, product_id) VALUES
(2, 1), (2, 5), (2, 13), (3, 7), (3, 15), (3, 16);

-- 购物车
INSERT INTO t_cart_item (user_id, product_id, quantity, selected) VALUES
(2, 19, 1, 1), (3, 20, 1, 1);

-- 订单
INSERT INTO t_order (id, order_no, user_id, total_amount, status) VALUES
(1, 'T202608050001', 2, 129.00, 3),
(2, 'T202608060001', 2, 99.00, 3),
(3, 'T202608080001', 2, 179.00, 3),
(4, 'T202608090001', 3, 119.00, 2);

INSERT INTO t_order_item (order_id, product_id, product_name, price, quantity) VALUES
(1, 2, '山水泼墨T恤', 129.00, 1),
(2, 14, '祥云刺绣棒球帽', 99.00, 1),
(3, 23, '国潮帆布鞋', 179.00, 1),
(4, 15, '极简纯色重磅T恤', 119.00, 1);

-- ========== 消息通知 / 好友聊天 / AI聊天 ==========

CREATE TABLE IF NOT EXISTS t_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '接收用户ID',
  type TINYINT DEFAULT 0 COMMENT '0系统通知 1优惠券 2活动',
  title VARCHAR(100) NOT NULL,
  content TEXT,
  is_read TINYINT DEFAULT 0 COMMENT '0未读 1已读',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息通知表';

CREATE TABLE IF NOT EXISTS t_friend (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  friend_id BIGINT NOT NULL,
  friend_name VARCHAR(50),
  status TINYINT DEFAULT 1 COMMENT '1正常 0拉黑',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_friend (user_id, friend_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友关系表';

CREATE TABLE IF NOT EXISTS t_chat_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sender_id BIGINT NOT NULL,
  receiver_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  is_read TINYINT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_sender_receiver (sender_id, receiver_id),
  INDEX idx_receiver (receiver_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天记录表';

CREATE TABLE IF NOT EXISTS t_ai_chat (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  role VARCHAR(20) NOT NULL COMMENT 'user/assistant',
  content TEXT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI聊天记录表';

-- 初始化好友关系（zhang和li互加好友）
INSERT IGNORE INTO t_friend (user_id, friend_id, friend_name) VALUES
(2, 3, 'li'),
(3, 2, 'zhang');

-- 初始化优惠券消息
INSERT INTO t_message (user_id, type, title, content) VALUES
(1, 1, '新人专享优惠券', '欢迎来到TIDE潮牌商城！新人立减50元，满299可用，有效期7天。'),
(2, 1, '新人专享优惠券', '欢迎来到TIDE潮牌商城！新人立减50元，满299可用，有效期7天。'),
(3, 1, '新人专享优惠券', '欢迎来到TIDE潮牌商城！新人立减50元，满299可用，有效期7天。');

-- ============================================================
-- 限量发售 / 抽签（Drop）
-- 说明：DropService/DropController 依赖这两张表，缺失会导致新环境启动即报错
-- ============================================================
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
    -- 唯一索引：数据库层兜底防重复参与
    UNIQUE KEY uk_drop_user (drop_id, user_id),
    KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发售参与记录表';

INSERT INTO t_drop (id, product_id, title, status, start_time, end_time, draw_time, total_stock, participant_count) VALUES
(1, 1,  '龙鳞刺绣卫衣 · 限量首发', 1, '2026-10-01 10:00:00', '2026-12-31 23:59:59', '2027-01-01 12:00:00', 50, 0),
(2, 5,  '机能工装冲锋衣 · 秋冬限定', 1, '2026-10-10 10:00:00', '2026-12-31 23:59:59', '2027-01-01 12:00:00', 30, 0),
(3, 22, '未来感银色夹克 · 联名款', 0, '2026-11-01 10:00:00', '2026-12-31 23:59:59', '2027-01-02 12:00:00', 20, 0);

-- ============================================================
-- 推荐算法升级：ItemCF 离线预计算所需表
-- 由 tide-recommend 启动时自动填充，无需手工插入数据
-- ============================================================
CREATE TABLE IF NOT EXISTS t_item_sim (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    item_id     BIGINT        NOT NULL COMMENT '物品ID',
    similar_id  BIGINT        NOT NULL COMMENT '相似物品ID',
    score       DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '相似度得分(0~1)',
    updated_at  DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_similar (item_id, similar_id),
    KEY idx_item_score (item_id, score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物品相似度矩阵(ItemCF离线预计算)';

CREATE TABLE IF NOT EXISTS t_item_hot (
    item_id     BIGINT        NOT NULL COMMENT '物品ID',
    hot_score   DECIMAL(12,6) NOT NULL DEFAULT 0 COMMENT '综合热度分(含时间衰减)',
    updated_at  DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品热度分(含时间衰减)';

CREATE TABLE IF NOT EXISTS t_rec_metric (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    metric_name  VARCHAR(50)   NOT NULL COMMENT '指标名 precision/recall/coverage',
    metric_value DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '指标值',
    k_value      INT           DEFAULT 10 COMMENT 'Top-K 的 K 值',
    algorithm    VARCHAR(50)   DEFAULT 'hybrid' COMMENT '算法标识',
    created_at   DATETIME      DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推荐效果评估指标';

-- 离线预计算按时间窗口扫描行为表，需要 created_at 索引
ALTER TABLE t_user_behavior ADD INDEX idx_created_at (created_at);
