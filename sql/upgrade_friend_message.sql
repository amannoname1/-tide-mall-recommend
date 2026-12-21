-- ============================================================
-- 好友与消息系统升级
-- ------------------------------------------------------------
-- 解决的问题：
--   1) 原先"好友"只能在 init.sql 里硬编码（zhang↔li），用户无法自行添加；
--   2) 没有好友申请流程，无法体现"申请 → 同意 → 成为好友"的完整业务；
--   3) 消息中心三个分类（优惠券/系统通知/活动）缺少来源与发送人信息，
--      管理员无法在后台向指定用户发消息。
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 1. 好友申请表
--    状态机：0待处理 → 1已同意 / 2已拒绝
--    设计要点：唯一索引以 (from_user_id, to_user_id) 建，
--    同一对用户重复申请会被拦截（业务层再给出友好提示）。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_friend_request (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    from_user_id BIGINT      NOT NULL COMMENT '申请人',
    to_user_id   BIGINT      NOT NULL COMMENT '被申请人',
    message      VARCHAR(200) DEFAULT NULL COMMENT '申请附言',
    status       TINYINT     DEFAULT 0 COMMENT '0待处理 1已同意 2已拒绝',
    created_at   DATETIME    DEFAULT CURRENT_TIMESTAMP,
    handled_at   DATETIME    DEFAULT NULL COMMENT '处理时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_from_to (from_user_id, to_user_id),
    KEY idx_to_status (to_user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友申请表';

-- ------------------------------------------------------------
-- 2. 消息表补充字段
--    type 语义扩展：0系统通知 1优惠券 2活动
--    新增 sender_id（管理员发送时记录操作人）、sender_name
-- ------------------------------------------------------------
ALTER TABLE t_message
    ADD COLUMN sender_id   BIGINT       DEFAULT NULL COMMENT '发送人ID(管理员推送时记录)' AFTER user_id,
    ADD COLUMN sender_name VARCHAR(50)  DEFAULT NULL COMMENT '发送人名称' AFTER sender_id;

-- ------------------------------------------------------------
-- 3. 为用户搜索加索引（按用户名/昵称模糊查）
-- ------------------------------------------------------------
-- 若已存在 idx_nickname 会报错，可忽略
ALTER TABLE t_user ADD INDEX idx_nickname (nickname);

-- ------------------------------------------------------------
-- 4. 示例数据：让 admin 也能立刻体验好友功能
--    预置 admin ↔ zhang 的互加关系（便于演示"admin给zhang发消息"）
-- ------------------------------------------------------------
INSERT IGNORE INTO t_friend (user_id, friend_id, friend_name, status) VALUES
(1, 2, 'zhang', 1),
(2, 1, 'admin', 1);