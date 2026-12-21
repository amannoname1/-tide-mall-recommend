-- ============================================================
-- 开店申请 + 订单审核时序修正
-- ============================================================
USE tide_mall;

-- ------------------------------------------------------------
-- 开店申请表
--   用户提交 -> 管理员审核 -> 通过后自动建店并把用户升级为商家(role=2)
-- ------------------------------------------------------------
DROP TABLE IF EXISTS t_shop_apply;
CREATE TABLE t_shop_apply (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    user_id       BIGINT      NOT NULL,
    shop_name     VARCHAR(100) NOT NULL,
    shop_desc     VARCHAR(500) DEFAULT NULL,
    contact_phone VARCHAR(20)  NOT NULL,
    location      VARCHAR(100) DEFAULT NULL,
    -- 0待审核 1已通过 2已拒绝
    status        TINYINT      DEFAULT 0,
    reject_reason VARCHAR(300) DEFAULT NULL,
    shop_id       BIGINT       DEFAULT NULL COMMENT '通过后生成的店铺',
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    audited_at    DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_status (status, created_at DESC),
    KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='开店申请';

-- ------------------------------------------------------------
-- 订单审核时序：改成"付款前审核"
--   audit_status: 0待审核 1商家已接单(可付款) 2商家拒单
--   status 含义不变：0待付款 1已付款 2已发货 3已完成 4已取消
--
--   历史订单：已付款的视为已接单
-- ------------------------------------------------------------
UPDATE t_order SET audit_status = 1 WHERE status >= 1;

-- 未付款的旧订单也放行，避免卡住
UPDATE t_order SET audit_status = 1 WHERE audit_status = 0 AND status = 0 AND created_at < NOW();

SELECT '开店申请' AS info, COUNT(*) AS cnt FROM t_shop_apply
UNION ALL SELECT '待审核订单', COUNT(*) FROM t_order WHERE audit_status = 0;