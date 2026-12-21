-- 评价投票计数：加历史基线字段
--
-- 背景：引入投票表后，展示的票数 = 历史基线 + 投票记录数。
--   历史基线在第一次有人投票时锁定（取当时的旧值），之后不再变化。
--   这样老数据不会归零，取消/切换也能正确回落。
USE tide_mall;

DROP PROCEDURE IF EXISTS add_base_col;

DELIMITER $$

CREATE PROCEDURE add_base_col(IN p_col VARCHAR(64), IN p_def TEXT)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_review'
      AND COLUMN_NAME = p_col
  ) THEN
    SET @ddl = CONCAT('ALTER TABLE t_review ADD COLUMN `', p_col, '` ', p_def);
    PREPARE stmt FROM @ddl;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$

DELIMITER ;

CALL add_base_col('base_helpful',   'INT DEFAULT NULL COMMENT ''历史票数基线，NULL 表示未锁定''');
CALL add_base_col('base_unhelpful', 'INT DEFAULT NULL COMMENT ''历史票数基线，NULL 表示未锁定''');

DROP PROCEDURE IF EXISTS add_base_col;

SELECT COLUMN_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'tide_mall' AND TABLE_NAME = 't_review'
  AND COLUMN_NAME LIKE 'base%';