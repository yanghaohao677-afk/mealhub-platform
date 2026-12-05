package com.mealhub.service;

import com.mealhub.dto.*;
import com.mealhub.entity.OrderDetail;
import com.mealhub.entity.Orders;
import com.mealhub.result.PageResult;
import com.mealhub.vo.OrderPaymentVO;
import com.mealhub.vo.OrderStatisticsVO;
import com.mealhub.vo.OrderSubmitVO;
import com.mealhub.vo.OrderVO;

import java.util.List;

public interface OrderService {

    /**
     * 用户下单
     * @param ordersSubmitDTO
     * @return
     */
    OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO);

    /**
     * 订单落库（写事务边界）：插入订单 + 明细 + 清空购物车
     */
    OrderSubmitVO saveOrder(Orders orders, List<OrderDetail> orderDetailList, Long userId);

    /**
     * 订单支付
     * @param ordersPaymentDTO
     * @return
     */
    OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception;

    /**
     * 支付成功，修改订单状态
     * @param outTradeNo
     */
    void paySuccess(String outTradeNo);

    /**
     * 历史订单查询
     * @param ordersPageQueryDTO
     * @return
     */
    PageResult historyOrders(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 获取订单详情
     * @param orderId
     * @return
     */
    OrderVO orderDetail(Long orderId, Boolean isBusiness);

    /**
     * 取消订单
     * @param id
     */
    void cancelOrder(Long id, String cancelReason, boolean isBusiness);

    /**
     * 再来一单
     * @param id
     */
    void reorder(Long id);

    /**
     * 订单搜索
     * @param ordersPageQueryDTO
     * @return
     */
    PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 各个状态的订单数量统计
     * @return
     */
    OrderStatisticsVO statistics();

    /**
     * 接单
     * @param id
     */
    void confirmOrder(Long id);

    /**
     * 拒单
     * @param ordersRejectionDTO
     */
    void rejectOrder(OrdersRejectionDTO ordersRejectionDTO);

    /**
     * 派送订单
     * @param id
     */
    void deliveryOrder(Long id);

    /**
     * 订单完成
     * @param id
     */
    void completeOrder(Long id);

    /**
     * 催单
     * @param id
     */
    void urgeOrder(Long id);
}
