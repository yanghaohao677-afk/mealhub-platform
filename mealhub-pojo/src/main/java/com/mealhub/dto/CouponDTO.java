package com.mealhub.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * B 端优惠券创建/编辑请求。
 */
@Data
public class CouponDTO implements Serializable {

    /** 编辑时必填；创建时忽略 */
    private Long id;

    private String name;

    private String description;

    /** 固定抵扣金额 */
    private BigDecimal discountAmount;

    /** 使用门槛 */
    private BigDecimal minAmount;

    /** 发放总量，0 表示不限量 */
    private Integer totalCount;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime claimStartTime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime claimEndTime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime useStartTime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime useEndTime;
}
