-- MealHub B 端管理员标识
-- 适用数据库：MySQL 8.0+
-- 说明：
-- 1. 已有员工默认 is_admin=0（普通员工），不影响原有登录和业务。
-- 2. 该脚本按版本执行一次；执行前请先备份 employee 表。
-- 3. 设置管理员：UPDATE employee SET is_admin = 1 WHERE id = ?;
-- 4. 取消管理员：UPDATE employee SET is_admin = 0 WHERE id = ?;

ALTER TABLE `employee`
    ADD COLUMN `is_admin` tinyint NOT NULL DEFAULT 0 COMMENT '0普通员工 1管理员' AFTER `status`;
