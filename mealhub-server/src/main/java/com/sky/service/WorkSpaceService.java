package com.sky.service;

import com.sky.vo.BusinessDataVO;
import com.sky.vo.DishOverViewVO;
import com.sky.vo.OrderOverViewVO;
import com.sky.vo.SetmealOverViewVO;

import java.time.LocalDate;

public interface WorkSpaceService {

    /**
     * 查询今日运营数据
     *
     */
    BusinessDataVO getBusinessData(LocalDate date);

    /**
     * 查询套餐总览
     */
    SetmealOverViewVO getSetmealOverview();

    /**
     * 查询菜品总览
     */
    DishOverViewVO getDishOverview();

    /**
     * 查询订单管理数据
     */
    OrderOverViewVO getOrderOverview();

    /**
     * 查询30天的运营数据
     */
    BusinessDataVO getBusinessDataFor30Days(LocalDate begin, LocalDate end);
}
