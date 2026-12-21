USE tide_mall;

SET @stmt = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='t_cart_item' AND column_name='size_label'),
    'DO 0', 'ALTER TABLE t_cart_item ADD COLUMN size_label VARCHAR(10) NOT NULL DEFAULT ''''');
PREPARE migration FROM @stmt;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @stmt = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='t_order_item' AND column_name='size_label'),
    'DO 0', 'ALTER TABLE t_order_item ADD COLUMN size_label VARCHAR(10) NULL');
PREPARE migration FROM @stmt;
EXECUTE migration;
DEALLOCATE PREPARE migration;

CREATE TABLE IF NOT EXISTS t_recommend_dismissal (
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, product_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS t_shop_follow (
    user_id BIGINT NOT NULL,
    shop_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, shop_id),
    KEY idx_shop (shop_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS t_store_alert (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    kind VARCHAR(10) NOT NULL,
    subject_id BIGINT NOT NULL,
    size_label VARCHAR(10) NOT NULL DEFAULT '',
    target_price DECIMAL(10,2),
    sent_at DATETIME,
    UNIQUE KEY uk_subscription (user_id, kind, subject_id, size_label)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS t_order_return (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_item_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT,
    reason VARCHAR(300) NOT NULL,
    tracking_no VARCHAR(80),
    decision VARCHAR(300),
    status VARCHAR(20) NOT NULL DEFAULT 'requested',
    refund_amount DECIMAL(10,2),
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_return_item (order_item_id),
    KEY idx_buyer (buyer_id),
    KEY idx_seller (seller_id)
) ENGINE=InnoDB;

SET @stmt = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='t_idle_audit' AND column_name='received_at'),
    'DO 0', 'ALTER TABLE t_idle_audit ADD COLUMN received_at DATETIME, ADD COLUMN returned_at DATETIME, ADD COLUMN return_tracking VARCHAR(80)');
PREPARE migration FROM @stmt;
EXECUTE migration;
DEALLOCATE PREPARE migration;
