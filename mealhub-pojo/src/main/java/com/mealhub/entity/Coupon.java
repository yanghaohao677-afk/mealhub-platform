package com.mealhub.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 普通优惠券模板。
 *
 * <p>totalCount=0 表示不限制领取数量；大于 0 时按 claimedCount 控制库存。
 * 用户领取时会把金额和有效期快照到 user_coupon，后续编辑模板不影响已领取的券。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Coupon implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 未上架 */
    public static final Integer OFF = 0;
    /** 已上架 */
    public static final Integer ON = 1;

    private Long id;

    private String name;

    private String description;

    /** 固定抵扣金额 */
    private BigDecimal discountAmount;

    /** 使用门槛，订单原价达到该值才可用 */
    private BigDecimal minAmount;

    /** 发放总量，0 表示不限量 */
    private Integer totalCount;

    private Integer claimedCount;

    private LocalDateTime claimStartTime;

    private LocalDateTime claimEndTime;

    private LocalDateTime useStartTime;

    private LocalDateTime useEndTime;

    private Integer status;

    /** 1 表示该券用于秒杀活动，普通领取接口不再允许领取 */
    private Integer isSeckill;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Long createUser;

    private Long updateUser;
}
