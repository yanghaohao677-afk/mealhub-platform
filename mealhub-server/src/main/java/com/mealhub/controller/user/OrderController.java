package com.mealhub.controller.user;

import com.mealhub.dto.OrdersPageQueryDTO;
import com.mealhub.dto.OrdersPaymentDTO;
import com.mealhub.dto.OrdersSubmitDTO;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.OrderService;
import com.mealhub.vo.OrderPaymentVO;
import com.mealhub.vo.OrderSubmitVO;
import com.mealhub.vo.OrderVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("userOrderController")
@RequestMapping("/user/order")
@Slf4j
@Api(tags = "C端-用户订单相关接口")
public class OrderController {

    @Autowired
    private OrderService orderService;

    /**
     * 用户下单（创建订单）
     * @param ordersSubmitDTO
     */
    @PostMapping("/submit")
    @ApiOperation("用户下单（创建订单）")
    public Result<OrderSubmitVO> submitOrder(@RequestBody OrdersSubmitDTO ordersSubmitDTO) {
        log.info("用户下单（创建订单）: {}", ordersSubmitDTO);
        OrderSubmitVO orderSubmitVO = orderService.submitOrder(ordersSubmitDTO);
        return Result.success(orderSubmitVO);
    }

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO
     * @return
     */
    @PutMapping("/payment")
    @ApiOperation("订单支付")
    public Result<OrderPaymentVO> payment(@RequestBody OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        log.info("订单支付：{}", ordersPaymentDTO);
        OrderPaymentVO orderPaymentVO = orderService.payment(ordersPaymentDTO);
        log.info("生成预支付交易单：{}", orderPaymentVO);
        orderService.paySuccess(ordersPaymentDTO.getOrderNumber());
        return Result.success(orderPaymentVO);
    }

    /**
     * 历史订单查询
     *
     * @param ordersPageQueryDTO
     */
    @GetMapping("/historyOrders")
    @ApiOperation("历史订单查询")
    public Result<PageResult> historyOrders(OrdersPageQueryDTO ordersPageQueryDTO) {
        log.info("历史订单查询: {}", ordersPageQueryDTO);
        return Result.success(orderService.historyOrders(ordersPageQueryDTO));
    }

    /**
     * 获取订单详情
     *
     * @param id
     * @return
     */
    @GetMapping("/orderDetail/{id}")
    @ApiOperation("获取订单详情")
    public Result<OrderVO> orderDetail(@PathVariable Long id) {
        log.info("获取订单详情: {}", id);
        return Result.success(orderService.orderDetail(id, false));
    }

    /**
     * 取消订单
     *
     * @param id
     */
    @PutMapping("/cancel/{id}")
    @ApiOperation("取消订单")
    public Result cancelOrder(@PathVariable Long id) {
        log.info("取消订单: {}", id);
        orderService.cancelOrder(id, "用户取消", false);
        return Result.success();
    }

    /**
     * 再来一单
     *
     * @param id
     */
    @PostMapping("/repetition/{id}")
    @ApiOperation("再来一单")
    public Result reorder(@PathVariable Long id) {
        log.info("再来一单: {}", id);
        orderService.reorder(id);
        return Result.success();
    }

    /**
     * 催单
     *
     * @param id
     */
    @GetMapping("/reminder/{id}")
    @ApiOperation("催单")
    public Result urgeOrder(@PathVariable Long id) {
        log.info("催单: {}", id);
        orderService.urgeOrder(id);
        return Result.success();
    }

}
