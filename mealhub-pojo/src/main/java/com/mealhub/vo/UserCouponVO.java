package com.mealhub.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * C 端“我的优惠券”展示对象。
 */
@Data
public class UserCouponVO implements Serializable {

    private Long id;

    private Long couponId;

    private String couponName;

    private BigDecimal discountAmount;

    private BigDecimal minAmount;

    /** 1 未使用，2 已使用，3 已过期 */
    private Integer status;

    private LocalDateTime receiveTime;

    private LocalDateTime useStartTime;

    private LocalDateTime expireTime;

    private LocalDateTime useTime;

    private Long orderId;
}
