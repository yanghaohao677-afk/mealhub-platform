package com.mealhub.mapper;

import com.mealhub.dto.CategoryPageQueryDTO;
import com.mealhub.entity.Category;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface CategoryMapper {
    /**
     * 新增分类
     * @param category
     */
    @Insert("insert into category (type, name, sort, status, create_time, update_time, create_user, update_user) " +
            "values (#{type}, #{name}, #{sort}, #{status}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser})")
    void insert(Category category);

    /**
     * 修改分类
     * @param category
     */
    void update(Category category);


    /**
     * 根据id删除分类
     * @param id
     */
    @Delete("delete from category where id = #{id}")
    void deleteById(Long id);

    /**
     * 分页查询分类
     * @param categoryPageQueryDTO
     * @return
     */
    List<Category> pageQuery(CategoryPageQueryDTO categoryPageQueryDTO);

    /**
     * 根据类型查询分类
     * @param type
     * @return
     */
    List<Category> list(Integer type);

    /**
     * 根据名称查询分类
     * @param name
     * @return
     */
    @Select("select id, type, name, sort, status, create_time, update_time, create_user, update_user from category where name = #{name}")
    Category getByName(String name);

    /**
     * 根据id查询分类
     * @param id
     * @return
     */
    @Select("select id, type, name, sort, status, create_time, update_time, create_user, update_user from category where id = #{id}")
    Category getById(Long id);

    /**
     * 根据类型查询起售中的分类
     * @param type
     * @return
     */
    List<Category> listAble(Integer type);
}
