package com.mealhub.component;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 基于 Redis ZSet 的订单支付超时延迟队列
 *
 * 核心思想：把"每分钟全表扫描谁超时了"换成"谁超时了到点自己冒出来"。
 *  - ZADD：下单时入队，score = 到期时间戳（下单时间 + 15 分钟）
 *  - ZREM：支付成功 / 主动取消时出队
 *  - ZRANGEBYSCORE：消费端定时捞出 score <= now 的成员（即已到期仍未支付）
 *
 * 关键定位：Redis 只负责"调度的精确性 + 省 DB 扫描"，
 * 正确性的最后一道防线仍是 DB 的 CAS —— 所以消费端取消依旧走 cancelIfMatch，
 * 用来兜住"ZREM 漏删""支付与取消并发竞态"等边界。
 */
@Component
@Slf4j
public class OrderTimeoutDelayQueue {

    /** 延迟队列的 ZSet key */
    private static final String QUEUE_KEY = "order:timeout";

    /** 支付超时时长（分钟），测试时可临时调小 */
    public static final int TIMEOUT_MINUTES = 15;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 下单时入队
     *
     * @param orderId   订单主键
     * @param orderTime 下单时间
     */
    public void add(Long orderId, LocalDateTime orderTime) {
        LocalDateTime expireAt = orderTime.plusMinutes(TIMEOUT_MINUTES);
        double score = expireAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        // member 统一存字符串，避免 JSON 反序列化时 Long/Integer 类型漂移
        redisTemplate.opsForZSet().add(QUEUE_KEY, String.valueOf(orderId), score);
        log.info("订单入延迟队列，orderId={}，到期时间={}", orderId, expireAt);
    }

    /**
     * 支付成功 / 主动取消时出队
     */
    public void remove(Long orderId) {
        redisTemplate.opsForZSet().remove(QUEUE_KEY, String.valueOf(orderId));
    }

    /**
     * 捞出已到期（score <= 当前时间）的订单，并原子"认领"（删除成功才算抢到）
     *
     * @param limit 单批上限，防止一次捞太多打满下游
     * @return 本实例真正认领到的订单 id
     */
    public List<Long> pollDue(int limit) {
        long now = System.currentTimeMillis();
        Set<Object> due = redisTemplate.opsForZSet().rangeByScore(QUEUE_KEY, 0, now, 0, limit);
        List<Long> claimedIds = new ArrayList<>();
        if (due == null || due.isEmpty()) {
            return claimedIds;
        }
        for (Object member : due) {
            // remove 返回真正被删除的成员数：>0 = 本次抢到（多实例下只有一个能删成功）；0 = 已被别的实例处理
            Long removed = redisTemplate.opsForZSet().remove(QUEUE_KEY, member);
            if (removed != null && removed > 0) {
                claimedIds.add(Long.parseLong(String.valueOf(member)));
            }
        }
        return claimedIds;
    }
}