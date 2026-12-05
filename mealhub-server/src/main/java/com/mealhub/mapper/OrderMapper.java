package com.mealhub.mapper;

import com.github.pagehelper.Page;
import com.mealhub.dto.OrdersPageQueryDTO;
import com.mealhub.entity.OrderDetail;
import com.mealhub.entity.Orders;
import com.mealhub.vo.OrderOverViewVO;
import com.mealhub.vo.OrderStatisticsVO;
import com.mealhub.vo.OrderVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderMapper {

    /**
     * 新增订单
     * @param orders
     */
    void insert(Orders orders);

    /**
     * 批量插入订单明细表
     * @param orderDetailList
     */
    void insertOrderDetails(@Param("orderDetailList") List<OrderDetail> orderDetailList);

    /**
     * 根据订单号和用户id查询订单
     * @param orderNumber
     * @param userId
     */
    @Select("select * from orders where number = #{orderNumber} and user_id= #{userId}")
    Orders getByNumberAndUserId(String orderNumber, Long userId);

    /**
     * 修改订单信息
     * @param orders
     */
    void update(Orders orders);

    /**
     * 原子取消：仅当订单当前状态属于 expectedStatuses 时，才置为已取消；
     * 并在同一条 SQL 内原子完成"已支付→退款"的状态翻转。
     * @return 受影响行数：1=取消成功；0=状态不符或已被并发请求抢先改变
     */
    int cancelIfMatch(@Param("id") Long id,
                      @Param("expectedStatuses") List<Integer> expectedStatuses,
                      @Param("cancelReason") String cancelReason,
                      @Param("cancelTime") LocalDateTime cancelTime);

    /**
     * 通用状态 CAS：仅当当前状态等于 expectedStatus 时才流转到 newStatus
     * @return 受影响行数：1=流转成功；0=当前状态不符或已被并发改变
     */
    int updateStatusIfMatch(@Param("id") Long id,
                            @Param("expectedStatus") Integer expectedStatus,
                            @Param("newStatus") Integer newStatus);

    /**
     * 原子拒单：仅当"待接单(2)"时才置为已取消(6)+退款(2)，并写拒单原因、取消时间
     * @return 受影响行数：1=拒单成功；0=非待接单或已被并发接单/取消
     */
    int rejectIfMatch(@Param("id") Long id,
                      @Param("rejectionReason") String rejectionReason,
                      @Param("cancelTime") LocalDateTime cancelTime);

    /**
     * 原子完成：仅当"派送中(4)"才置为已完成(5)，并记录送达时间
     * @return 受影响行数：1=完成成功；0=非派送中或已被并发改变
     */
    int completeIfMatch(@Param("id") Long id,
                        @Param("deliveryTime") LocalDateTime deliveryTime);

    /**
     * 原子支付成功：仅当"待付款(1)且未支付(pay_status=0)"才置为待接单(2)+已支付(1)并写结账时间
     * @return 1=首次支付成功；0=已支付(重复回调)或已被并发改变(如取消)
     */
    int paySuccessIfMatch(@Param("id") Long id,
                          @Param("checkoutTime") LocalDateTime checkoutTime);

    /**
     * 订单分页查询
     * @param ordersPageQueryDTO
     * @return
     */
    Page<OrderVO> pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 根据订单id查询订单明细
     * @param id
     * @return
     */
    @Select("select * from order_detail where order_id = #{id}")
    List<OrderDetail> getOrderDetailsByOrderId(Long id);

    /**
     * 根据订单id查询订单
     * @param id
     * @return
     */
    @Select("select * from orders where id = #{id}")
    OrderVO getOrderById(Long id);

    /**
     * 订单统计
     * @return
     */
    OrderStatisticsVO statistics();

    /**
     * 根据状态和下单时间查询订单（未支付的订单）
     * @param status
     * @param orderTime
     */
    @Select("select * from orders where status = #{status} and order_time <#{orderTime}")
    List<Orders> getByStatusAndOrderTime(@Param("status") Integer status, @Param("orderTime") LocalDateTime orderTime);

    /**
     * 查询所有状态的订单数量
     * 待接单数量 2、待派送数量 3、已完成数量 5、总订单数量、已取消数量 6
     * @return
     */
    @Select("select " +
            "ifnull(sum(case when status = 2 then 1 else 0 end), 0) as waitingOrders, " +
            "ifnull(sum(case when status = 3 then 1 else 0 end), 0) as deliveredOrders, " +
            "ifnull(sum(case when status = 5 then 1 else 0 end), 0) as completedOrders, " +
            "ifnull(sum(case when status = 6 then 1 else 0 end), 0) as cancelledOrders, " +
            "count(*) as allOrders " +
            "from orders")
    OrderOverViewVO getOrderOverview();
}
