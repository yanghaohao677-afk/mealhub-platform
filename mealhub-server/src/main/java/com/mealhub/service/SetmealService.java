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
     * 根据条件查询起售套餐；实现类负责缓存、空值短 TTL 和重建互斥。
     *
     * @param setmeal 查询条件
     * @return 套餐列表
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据套餐 id 查询包含的菜品；实现类负责缓存与空值短 TTL。
     *
     * @param id 套餐 id
     * @return 套餐明细列表
     */
    List<DishItemVO> getDishItemById(Long id);

    /**
     * 删除套餐分类缓存；实现类应在数据库事务提交后执行。
     *
     * @param categoryId 分类 id
     */
    void cleanSetmealCache(Long categoryId);

    /**
     * 删除套餐明细缓存；实现类应在数据库事务提交后执行。
     *
     * @param setmealId 套餐 id
     */
    void cleanDishItemCache(Long setmealId);
}
