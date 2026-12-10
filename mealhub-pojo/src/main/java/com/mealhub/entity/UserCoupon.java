package com.mealhub.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户领取的优惠券。
 *
 * <p>金额和使用期限是领取时的快照；status：1 未使用，2 已使用，3 已过期。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserCoupon implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 优惠券状态: 1 未使用，2 已使用，3 已过期
     */
    public static final Integer UNUSED = 1;
    public static final Integer USED = 2;
    public static final Integer EXPIRED = 3;

    private Long id;

    private Long userId;

    private Long couponId;

    private String couponName;

    private BigDecimal discountAmount;

    private BigDecimal minAmount;

    private LocalDateTime useStartTime;

    private LocalDateTime expireTime;

    private LocalDateTime receiveTime;

    private Integer status;

    private LocalDateTime useTime;

    private Long orderId;
}
