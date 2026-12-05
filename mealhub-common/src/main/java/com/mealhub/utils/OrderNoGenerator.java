package com.mealhub.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * 订单号生成器：业务前缀 + 日期 + 雪花ID后12位
 * 使用 Redis 做唯一性兜底
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNoGenerator {

    private final StringRedisTemplate redisTemplate;
    private final SnowflakeIdWorker snowflakeIdWorker;

    /** 订单号前缀 */
    public static final String PREFIX_ORDER = "OD";
    public static final String PREFIX_PAY   = "PY";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** Redis 防重 key 前缀 */
    private static final String REDIS_KEY_PREFIX = "order:no:";

    /** 最大重试次数 */
    private static final int MAX_RETRY = 3;

    /**
     * 生成订单号
     * @param prefix 业务前缀，如 OD、PY
     * @return 订单号
     */
    public String generate(String prefix) {
        for (int i = 0; i < MAX_RETRY; i++) {
            String date = LocalDate.now().format(DATE_FMT);
            long snowflakeId = snowflakeIdWorker.nextId();
            // 取雪花后 12 位，防止太长
            String suffix = String.format("%012d", snowflakeId % 1_000_000_000_000L);
            String orderNo = prefix + date + suffix;

            // Redis SETNX 兜底防重
            Boolean success = redisTemplate.opsForValue()
                    .setIfAbsent(REDIS_KEY_PREFIX + orderNo, "1", 1, TimeUnit.DAYS);
            if (Boolean.TRUE.equals(success)) {
                return orderNo;
            }
            log.warn("订单号重复，重试中：{}", orderNo);
        }
        throw new RuntimeException("订单号生成失败，请重试");
    }

    /** 生成订单号（默认 OD 前缀） */
    public String generateOrderNo() {
        return generate(PREFIX_ORDER);
    }

    /** 生成支付流水号 */
    public String generatePayNo() {
        return generate(PREFIX_PAY);
    }
}