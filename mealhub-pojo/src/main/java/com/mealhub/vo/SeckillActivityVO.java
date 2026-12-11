package com.mealhub.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀活动展示对象，带关联优惠券信息。
 */
@Data
public class SeckillActivityVO implements Serializable {

    private Long id;

    // 优惠券id
    private Long couponId;

    // 优惠券名称
    private String couponName;

    // 满减金额
    private BigDecimal discountAmount;

    // 最低消费金额
    private BigDecimal minAmount;

    // 使用开始时间
    private LocalDateTime useStartTime;

    // 使用结束时间
    private LocalDateTime useEndTime;

    // 秒杀开始时间
    private LocalDateTime startTime;

    // 秒杀结束时间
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
}
