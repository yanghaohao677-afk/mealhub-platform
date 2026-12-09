-- MealHub 用户黑名单字段
-- 适用数据库：MySQL 8.0+
-- 说明：
-- 1. 已有 user 数据统一补为 status=1（正常），不影响现有用户登录。
-- 2. 该脚本按版本执行一次；执行前请先备份 user 表。
-- 3. 本阶段不引入 Redis 用户状态缓存，C 端拦截器每次直接查 MySQL。

ALTER TABLE `user`
    ADD COLUMN `status` tinyint NOT NULL DEFAULT 1 COMMENT '用户状态 1正常 0拉黑' AFTER `create_time`,
    ADD COLUMN `blacklist_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL COMMENT '拉黑原因' AFTER `status`,
    ADD COLUMN `blacklist_time` datetime DEFAULT NULL COMMENT '拉黑时间' AFTER `blacklist_reason`,
    ADD COLUMN `operator_id` bigint DEFAULT NULL COMMENT '执行拉黑操作的员工id' AFTER `blacklist_time`,
    ADD KEY `idx_user_status_create` (`status`, `create_time`);
