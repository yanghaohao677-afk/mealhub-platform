package com.mealhub.service;

import com.mealhub.dto.CategoryDTO;
import com.mealhub.dto.CategoryPageQueryDTO;
import com.mealhub.entity.Category;
import com.mealhub.result.PageResult;

import java.util.List;

public interface CategoryService {

    /**
     * 新增分类
     * @param categoryDTO
     */
    void add(CategoryDTO categoryDTO);

    /**
     * 修改分类
     * @param categoryDTO
     */
    void update(CategoryDTO categoryDTO);

    /**
     * 修改分类状态
      * @param category
     */
    void updateStatus(Category category);


    /**
     * 删除分类
     * @param id
     */
    void deleteById(Long id);

    /**
     * 分页查询分类
     * @param categoryPageQueryDTO
     * @return
     */
    PageResult page(CategoryPageQueryDTO categoryPageQueryDTO);

    /**
     * 动态查询分类
     * @param type
     * @return
     */
    List<Category> list(Integer type);

    /**
     * 查询起售分类；实现类负责缓存、空值短 TTL 和重建互斥。
     *
     * @param type 分类类型，null 或 0 表示全部
     * @return 起售分类列表
     */
    List<Category> listAble(Integer type);
}
