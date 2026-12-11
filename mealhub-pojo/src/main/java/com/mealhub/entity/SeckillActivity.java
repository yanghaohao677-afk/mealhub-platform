package com.mealhub.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 秒杀优惠券活动。
 *
 * <p>availableStock 是 MySQL 侧最终库存；Redis 库存只用于高并发预扣。
 * 活动与 coupon 一对一，真正领取后写入 user_coupon，复用普通优惠券的使用链路。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillActivity implements Serializable {

    //序列版本
    private static final long serialVersionUID = 1L;

    // 草稿状态
    public static final Integer DRAFT = 0;

    // 上架状态
    public static final Integer ONLINE = 1;

    // 下架状态
    //public static final Integer OFFLINE = 2;

    // 秒杀活动id
    private Long id;

    // 优惠券id
    private Long couponId;

    // 活动开始时间
    private LocalDateTime startTime;

    // 活动结束时间
    private LocalDateTime endTime;

    // 总库存
    private Integer totalStock;

    // 可用库存
    private Integer availableStock;

    // 状态
    private Integer status;

    // 创建时间
    private LocalDateTime createTime;

    // 更新时间
    private LocalDateTime updateTime;

    // 创建人
    private Long createUser;

    // 更新人
    private Long updateUser;
}
