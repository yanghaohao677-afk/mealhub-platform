-- MealHub 秒杀优惠券：券标记 + 活动库存
-- Redis 只负责高并发预扣；seckill_activity.available_stock 与 user_coupon 唯一索引
-- 共同作为最终正确性兜底，避免 Redis 异常导致超卖。

ALTER TABLE `coupon`
    ADD COLUMN `is_seckill` tinyint NOT NULL DEFAULT '0'
    COMMENT '0普通券 1秒杀券' AFTER `status`;

CREATE TABLE `seckill_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `coupon_id` bigint NOT NULL COMMENT '优惠券模板id',
  `start_time` datetime NOT NULL COMMENT '秒杀开始时间',
  `end_time` datetime NOT NULL COMMENT '秒杀结束时间',
  `total_stock` int NOT NULL COMMENT '总库存',
  `available_stock` int NOT NULL COMMENT '数据库剩余库存',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0草稿 1进行中',
  `create_time` datetime DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `create_user` bigint DEFAULT NULL,
  `update_user` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seckill_coupon` (`coupon_id`),
  KEY `idx_seckill_status_time` (`status`,`start_time`,`end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='秒杀优惠券活动';
