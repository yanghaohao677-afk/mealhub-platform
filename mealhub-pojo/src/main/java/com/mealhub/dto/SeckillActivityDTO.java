package com.mealhub.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * B 端秒杀活动创建/编辑请求。
 */
@Data
public class SeckillActivityDTO implements Serializable {

    // 秒杀活动id
    private Long id;

    // 优惠券id
    private Long couponId;

    // 活动开始时间
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    // 活动结束时间
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    // 活动库存
    private Integer stock;
}
