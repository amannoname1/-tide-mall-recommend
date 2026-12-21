-- ============================================================
-- 评价投票（有用 / 没用）
--
-- 为什么单独建表：
--   原来 t_review.helpful 只是个自增计数，无法知道"谁点过"，
--   导致同一个人可以无限次点 +1，也可以反复取消。
--   这里按 (review_id, user_id) 唯一约束，一人一条记录：
--     vote =  1  有用
--     vote = -1  没用
--     删除记录    表示取消投票
--   同时把两个计数缓存回 t_review，列表查询不用每次 count。
-- ============================================================

USE tide_mall;

CREATE TABLE IF NOT EXISTS t_review_vote (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  review_id  BIGINT NOT NULL,
  user_id    BIGINT NOT NULL,
  -- 1 = 有用, -1 = 没用
  vote       TINYINT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_review_user (review_id, user_id),
  KEY idx_review (review_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价投票';

-- 评价表补一个"没用"计数
DROP PROCEDURE IF EXISTS add_review_col;
DELIMITER $$
CREATE PROCEDURE add_review_col(IN p_col VARCHAR(64), IN p_def TEXT)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_review' AND COLUMN_NAME = p_col
  ) THEN
    SET @ddl = CONCAT('ALTER TABLE t_review ADD COLUMN `', p_col, '` ', p_def);
    PREPARE stmt FROM @ddl;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$
DELIMITER ;

CALL add_review_col('unhelpful', 'INT DEFAULT 0 COMMENT ''没用票数''');
DROP PROCEDURE IF EXISTS add_review_col;

-- 把已有的 helpful 计数保留，unhelpful 从 0 开始
UPDATE t_review SET unhelpful = 0 WHERE unhelpful IS NULL;

SELECT '投票表已建' AS item, COUNT(*) AS votes FROM t_review_vote;