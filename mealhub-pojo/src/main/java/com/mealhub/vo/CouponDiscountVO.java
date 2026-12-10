package com.mealhub.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 下单时计算出的优惠券抵扣结果，不直接作为接口返回。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CouponDiscountVO implements Serializable {

    private Long userCouponId;

    private BigDecimal originalAmount;

    private BigDecimal discountAmount;
}
