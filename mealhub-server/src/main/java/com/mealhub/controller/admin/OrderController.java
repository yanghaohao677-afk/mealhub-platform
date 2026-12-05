package com.mealhub.controller.admin;

import com.mealhub.dto.OrdersCancelDTO;
import com.mealhub.dto.OrdersConfirmDTO;
import com.mealhub.dto.OrdersPageQueryDTO;
import com.mealhub.dto.OrdersRejectionDTO;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.OrderService;
import com.mealhub.vo.OrderStatisticsVO;
import com.mealhub.vo.OrderVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("adminOrderController")
@RequestMapping("/admin/order")
@Slf4j
@Api(tags = "B端-订单相关接口")
public class OrderController {

    @Autowired
    private OrderService orderService;

    /**
     * 订单搜索
     */
    @GetMapping("/conditionSearch")
    @ApiOperation("订单搜索")
    public Result<PageResult> conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        log.info("订单搜索: {}", ordersPageQueryDTO);
        return Result.success(orderService.conditionSearch(ordersPageQueryDTO));
    }

    /**
     * 各个状态的订单数量统计
     */
    @GetMapping("/statistics")
    @ApiOperation("各个状态的订单数量统计")
    public Result<OrderStatisticsVO> statistics() {
        log.info("各个状态的订单数量统计");
        return Result.success(orderService.statistics());
    }

    /**
     * 查询订单详情
     */
    @GetMapping("/details/{id}")
    @ApiOperation("查询订单详情")
    public Result<OrderVO> detail(@PathVariable Long id) {
        log.info("查询订单详情: {}", id);
        return Result.success(orderService.orderDetail(id, true));
    }

    /**
     * 接单
     *
     * @param ordersConfirmDTO
     */
    @PutMapping("/confirm")
    @ApiOperation("接单")
    public Result confirmOrder(@RequestBody OrdersConfirmDTO ordersConfirmDTO) {
        log.info("接单: {}", ordersConfirmDTO.getId());
        orderService.confirmOrder(ordersConfirmDTO.getId());
        return Result.success();
    }

    /**
     * 拒单
     *
     * @param ordersRejectionDTO
     */
    @PutMapping("/rejection")
    @ApiOperation("拒单")
    public Result rejectOrder(@RequestBody OrdersRejectionDTO ordersRejectionDTO) {
        log.info("拒单: {}", ordersRejectionDTO.getId());
        orderService.rejectOrder(ordersRejectionDTO);
        return Result.success();
    }

    /**
     * 取消订单
     *
     * @param ordersCancelDTO
     */
    @PutMapping("/cancel")
    @ApiOperation("取消订单")
    public Result cancelOrder(@RequestBody OrdersCancelDTO ordersCancelDTO) {
        log.info("取消订单: {} 取消原因 {}", ordersCancelDTO.getId(), ordersCancelDTO.getCancelReason());
        orderService.cancelOrder(ordersCancelDTO.getId(), ordersCancelDTO.getCancelReason(), true);
        return Result.success();
    }

    /**
     * 派送订单
     *
     * @param id
     */
    @PutMapping("/delivery/{id}")
    @ApiOperation("派送订单")
    public Result deliveryOrder(@PathVariable Long id) {
        log.info("派送订单: {}", id);
        orderService.deliveryOrder(id);
        return Result.success();
    }

    /**
     * 订单完成
     *
     * @param id
     */
    @PutMapping("/complete/{id}")
    @ApiOperation("订单完成")
    public Result completeOrder(@PathVariable Long id) {
        log.info("订单完成: {}", id);
        orderService.completeOrder(id);
        return Result.success();
    }
}
