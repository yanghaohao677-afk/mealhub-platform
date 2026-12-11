package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端秒杀活动分页查询参数。
 */
@Data
public class SeckillPageQueryDTO implements Serializable {

    private Integer page = 1;

    private Integer pageSize = 10;

    /** 0 草稿，1 进行中；为空查全部 */
    private Integer status;
}
