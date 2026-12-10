-- MealHub B 端员工手机号唯一约束
-- 适用数据库：MySQL 8.0+
--
-- 执行前必须先检查历史重复数据：
-- SELECT phone, COUNT(*) c FROM employee GROUP BY phone HAVING c > 1;
--
-- 若存在重复手机号，先由业务确认保留哪个员工账号，修复或禁用其余记录，
-- 不要直接执行本脚本，否则唯一索引会创建失败。
-- 当前 mealhub_phase6 测试库检查结果为无重复，可在测试库执行。

ALTER TABLE `employee`
    ADD UNIQUE KEY `uk_employee_phone` (`phone`);
