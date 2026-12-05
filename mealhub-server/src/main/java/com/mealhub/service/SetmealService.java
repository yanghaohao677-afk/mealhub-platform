package com.mealhub.service;

import com.mealhub.dto.SetmealDTO;
import com.mealhub.dto.SetmealPageQueryDTO;
import com.mealhub.entity.Setmeal;
import com.mealhub.result.PageResult;
import com.mealhub.vo.DishItemVO;
import com.mealhub.vo.SetmealVO;

import java.util.List;

public interface SetmealService {

    /**
     * 新增套餐
     */
    void save(SetmealDTO setmealDTO);

    /**
     * 套餐分页查询
     */
    PageResult pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);

    /**
     * 批量删除套餐
     */
    void delete(List<Long> ids);

    /**
     * 根据id查询套餐
     */
    SetmealVO getById(Long id);

    /**
     * 修改套餐
     */
    void update(SetmealDTO setmealDTO);

    /**
     * 套餐起售停售
     */
    void updateStatus(Long id, Integer status);

    /**
     * 根据条件查询套餐
     * @param setmeal
     * @return
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据套餐id查询包含的菜品
     */
    List<DishItemVO> getDishItemById(Long id);

    /**
     * 删除套餐关联的分类缓存
     */
    void cleanSetmealCache(Long categoryId);

    /**
     * 删除套餐关联的菜品缓存
     */
    void cleanDishItemCache(Long setmealId);
}
