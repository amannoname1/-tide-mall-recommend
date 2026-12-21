-- ============================================================
-- 手机号短信验证码登录
-- ------------------------------------------------------------
-- 说明：t_user 已有 phone 字段，这里补充唯一索引，
-- 保证"一个手机号只对应一个账号"，否则验证码登录无法唯一定位用户。
-- ============================================================
USE tide_mall;

-- 唯一索引：若已有重复手机号会报错，需先清理
ALTER TABLE t_user ADD UNIQUE KEY uk_phone (phone);

-- 为演示账号补齐手机号（已有则跳过）
UPDATE t_user SET phone = '13800000001' WHERE username = 'admin' AND phone IS NULL;
UPDATE t_user SET phone = '13800000002' WHERE username = 'zhang' AND phone IS NULL;
UPDATE t_user SET phone = '13800000003' WHERE username = 'li'    AND phone IS NULL;
UPDATE t_user SET phone = '13800000004' WHERE username = 'man'   AND phone IS NULL;