package com.mealhub.service.impl;

import com.mealhub.dto.OrderCountDTO;
import com.mealhub.entity.Orders;
import com.mealhub.mapper.DishMapper;
import com.mealhub.mapper.OrderMapper;
import com.mealhub.mapper.ReportMapper;
import com.mealhub.mapper.SetmealMapper;
import com.mealhub.service.WorkSpaceService;
import com.mealhub.vo.BusinessDataVO;
import com.mealhub.vo.DishOverViewVO;
import com.mealhub.vo.OrderOverViewVO;
import com.mealhub.vo.SetmealOverViewVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class WorkSpaceServiceImpl implements WorkSpaceService {

    @Autowired
    private ReportMapper reportMapper;
    @Autowired
    private SetmealMapper setmealMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private OrderMapper orderMapper;

    /**
     * 查询今日运营数据
     *
     */
    @Override
    public BusinessDataVO getBusinessData(LocalDate date) {
        //新增用户数（user）
        int newUsers = (int) reportMapper.getNewUserByDate(date);
        //订单完成率（orders）
        OrderCountDTO orderCount = reportMapper.getOrderCountByDate(date);
        double orderCompletionRate = orderCount.getTotal() == 0 ? 0.0 :
                (double) orderCount.getValid() / orderCount.getTotal();
        //营业额（orders）
        BigDecimal turnover = reportMapper.getTurnoverByDate(date.toString(), Orders.COMPLETED);
        double turnoverValue = turnover == null ? 0.0 : turnover.doubleValue();
        //平均客单价（orders） 营业额 / 有效订单数
        double averageTurnover = orderCount.getValid() == 0 ? 0.0 : turnoverValue / orderCount.getValid();
        //有效订单数（orders）
        int validOrderCount = orderCount.getValid();

        return BusinessDataVO.builder()
                .newUsers(newUsers)
                .orderCompletionRate(orderCompletionRate)
                .turnover(turnoverValue)
                .unitPrice(averageTurnover)
                .validOrderCount(validOrderCount)
                .build();
    }

    /**
     * 查询套餐总览
     */
    @Override
    public SetmealOverViewVO getSetmealOverview() {
        //查询起售和停售的套餐数量
        return setmealMapper.getSetmealSaleAndDiscontinued();
    }

    /**
     * 查询菜品总览
     */
    @Override
    public DishOverViewVO getDishOverview() {
        return dishMapper.getDishSaleAndDiscontinued();
    }

    /**
     * 查询订单管理数据
     */
    @Override
    public OrderOverViewVO getOrderOverview() {
        return orderMapper.getOrderOverview();
    }

    /**
     * 查询最近30天运营数据（区间聚合，用于报表概览）
     * 注意：概览的订单完成率、平均客单价必须基于区间总量重算，
     * 不能把每日的值相加或求平均，否则口径错误
     */
    @Override
    public BusinessDataVO getBusinessDataFor30Days(LocalDate begin, LocalDate end) {
        //新增用户数（user）区间求和
        int newUsers = (int) reportMapper.getNewUserByRange(begin, end);
        //订单总数与有效订单数（orders）区间统计
        OrderCountDTO orderCount = reportMapper.getOrderCountByRange(begin, end);
        //订单完成率 = 区间有效订单 / 区间总订单
        double orderCompletionRate = orderCount.getTotal() == 0 ? 0.0 :
                (double) orderCount.getValid() / orderCount.getTotal();
        //营业额（orders）区间求和，无订单时 sum 为 null 兑底 0
        BigDecimal turnover = reportMapper.getTurnoverByRange(begin, end, Orders.COMPLETED);
        double turnoverValue = turnover == null ? 0.0 : turnover.doubleValue();
        //平均客单价 = 区间营业额 / 区间有效订单数
        double unitPrice = orderCount.getValid() == 0 ? 0.0 : turnoverValue / orderCount.getValid();

        return BusinessDataVO.builder()
                .newUsers(newUsers)
                .orderCompletionRate(orderCompletionRate)
                .turnover(turnoverValue)
                .unitPrice(unitPrice)
                .validOrderCount(orderCount.getValid())
                .build();
    }
}
