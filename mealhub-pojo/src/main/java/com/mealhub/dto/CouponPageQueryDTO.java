package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端优惠券分页查询参数。
 */
@Data
public class CouponPageQueryDTO implements Serializable {

    private Integer page = 1;

    private Integer pageSize = 10;

    private String name;

    /** 0 未上架，1 已上架；为空查全部 */
    private Integer status;
}
