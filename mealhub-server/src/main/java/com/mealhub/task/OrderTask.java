package com.mealhub.task;

import com.mealhub.component.OrderTimeoutDelayQueue;
import com.mealhub.entity.Orders;
import com.mealhub.mapper.OrderMapper;
import com.mealhub.service.CouponService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * 自定义定时任务，实现订单状态定时处理
 */
@Component
@Slf4j
public class OrderTask {

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderTimeoutDelayQueue orderTimeoutDelayQueue;
    @Autowired
    private CouponService couponService;

    /**
     * 消费延迟队列：每 5 秒捞一次"已到期仍未支付"的订单，用 CAS 取消。
     * 取代原来"每分钟全表扫描"的快路径，精度更高、几乎不碰 DB 扫描。
     */
    @Scheduled(cron = "0/5 * * * * ?")
    public void processTimeoutOrdersByDelayQueue() {
        List<Long> dueOrderIds = orderTimeoutDelayQueue.pollDue(100);
        for (Long orderId : dueOrderIds) {
            // 正确性仍由 DB CAS 兜底：已支付/已取消的订单 status 不是 1，这里天然取消不动
            int affected = orderMapper.cancelIfMatch(orderId, List.of(Orders.PENDING_PAYMENT),
                    "订单超时未支付，系统自动取消", LocalDateTime.now());
            if (affected > 0) {
                couponService.restoreByOrderId(orderId);
                log.info("延迟队列自动取消超时订单，orderId={}", orderId);
            }
        }
    }

    /**
     * 处理支付超时订单
     */
    @Scheduled(cron = "0 * * * * ?")
    public void processTimeoutOrders() {
        log.info("处理支付超时订单: {}", new Date());

        LocalDateTime time = LocalDateTime.now().plusMinutes(-15);

        // select * from orders where status = 1 and order_time < time;
        List<Orders> ordersList = orderMapper.getByStatusAndOrderTime(Orders.PENDING_PAYMENT, time);
        if(ordersList != null && ordersList.size() > 0){
            ordersList.forEach(orders -> {
                int affected = orderMapper.cancelIfMatch(orders.getId(), List.of(Orders.PENDING_PAYMENT),
                        "订单超时未支付，系统自动取消", LocalDateTime.now());
                if (affected > 0) {
                    couponService.restoreByOrderId(orders.getId());
                }
            });
        }
    }

    /**
     * 处理“派送中”状态的订单
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void processDeliveryOrders() {
        log.info("处理“派送中”状态的订单: {}", new Date());

        //每天凌晨1点执行，处理“派送中”状态且已经下单一个小时以上的订单直接完成
        LocalDateTime time = LocalDateTime.now().plusHours(-1);
        List<Orders> ordersList = orderMapper.getByStatusAndOrderTime(Orders.DELIVERY_IN_PROGRESS, time);

        if(ordersList != null && ordersList.size() > 0){
            ordersList.forEach(orders -> {
                orderMapper.completeIfMatch(orders.getId(), LocalDateTime.now());
            });
        }
    }


}
