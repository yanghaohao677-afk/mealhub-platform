-- MealHub 普通优惠券：券模板、用户领取记录、订单优惠字段
-- 适用数据库：MySQL 8.0+
--
-- total_count = 0 表示不限量；大于 0 时由 claimed_count 控制库存。
-- user_coupon 保存领取时的金额和有效期快照，后续编辑券模板不影响已领取的券。

CREATE TABLE `coupon` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '优惠券名称',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL COMMENT '说明',
  `discount_amount` decimal(10,2) NOT NULL COMMENT '固定抵扣金额',
  `min_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '使用门槛',
  `total_count` int NOT NULL DEFAULT '0' COMMENT '发放总量，0不限量',
  `claimed_count` int NOT NULL DEFAULT '0' COMMENT '已领取数量',
  `claim_start_time` datetime NOT NULL COMMENT '领取开始时间',
  `claim_end_time` datetime NOT NULL COMMENT '领取结束时间',
  `use_start_time` datetime NOT NULL COMMENT '使用开始时间',
  `use_end_time` datetime NOT NULL COMMENT '使用结束时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0下架 1上架',
  `create_time` datetime DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `create_user` bigint DEFAULT NULL,
  `update_user` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_coupon_status_claim` (`status`,`claim_start_time`,`claim_end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='优惠券模板';

CREATE TABLE `user_coupon` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户id',
  `coupon_id` bigint NOT NULL COMMENT '优惠券模板id',
  `coupon_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '领取时券名称快照',
  `discount_amount` decimal(10,2) NOT NULL COMMENT '领取时抵扣金额快照',
  `min_amount` decimal(10,2) NOT NULL COMMENT '领取时门槛快照',
  `use_start_time` datetime NOT NULL COMMENT '使用开始时间',
  `expire_time` datetime NOT NULL COMMENT '过期时间',
  `receive_time` datetime NOT NULL COMMENT '领取时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1未使用 2已使用 3已过期',
  `use_time` datetime DEFAULT NULL COMMENT '使用时间',
  `order_id` bigint DEFAULT NULL COMMENT '使用订单id',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_coupon` (`user_id`,`coupon_id`),
  KEY `idx_user_coupon_user_status` (`user_id`,`status`),
  KEY `idx_user_coupon_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='用户优惠券';

ALTER TABLE `orders`
  ADD COLUMN `original_amount` decimal(10,2) DEFAULT NULL COMMENT '优惠前金额' AFTER `amount`,
  ADD COLUMN `discount_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '优惠券抵扣金额' AFTER `original_amount`,
  ADD COLUMN `user_coupon_id` bigint DEFAULT NULL COMMENT '使用的用户优惠券id' AFTER `discount_amount`,
  ADD KEY `idx_orders_user_coupon` (`user_coupon_id`);
