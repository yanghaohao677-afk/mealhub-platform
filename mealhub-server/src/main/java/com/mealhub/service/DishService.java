package com.mealhub.service;

import com.mealhub.dto.DishDTO;
import com.mealhub.dto.DishPageQueryDTO;
import com.mealhub.entity.Dish;
import com.mealhub.result.PageResult;
import com.mealhub.vo.DishVO;

import java.util.List;

public interface DishService {

    /**
     * 新增菜品
     * @param dishDTO
     */
    void save(DishDTO dishDTO);

    /**
     * 菜品分页查询
     * @param dishPageQueryDTO
     */
    PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO);

    /**
     * 根据分类id查询菜品
     * @param categoryId
     * @return
     */
    List<Dish> getByCategoryId(Long categoryId);

    /**
     * 批量删除菜品
     * @param ids
     */
    void deleteBatch(List<Long> ids);

    /**
     * 根据id查询菜品
     *
     * @param id
     * @return
     */
    DishVO getById(Long id);

    /**
     * 修改菜品
     * @param dishDTO
     */
    void update(DishDTO dishDTO);

    /**
     * 启用禁用菜品
     * @param status
     * @param id
     */
    void updateStatus(Integer status, Long id);

    /**
     * 根据分类查询包含口味的起售菜品；实现类负责缓存、空值短 TTL 和重建互斥。
     *
     * @param dish 查询条件，categoryId 为 null 表示全部
     * @return 菜品及口味列表
     */
    List<DishVO> listWithFlavor(Dish dish);
}
