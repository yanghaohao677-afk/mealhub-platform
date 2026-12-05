package com.mealhub.mapper;

import com.mealhub.dto.DishPageQueryDTO;
import com.mealhub.entity.Dish;
import com.mealhub.entity.DishFlavor;
import com.mealhub.vo.DishOverViewVO;
import com.mealhub.vo.DishVO;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DishMapper {

    /*
     * 新增菜品
     * 并让菜品id自增回显
     * @param dish
     */
    @Options(keyProperty = "id", useGeneratedKeys = true)
    @Insert("insert into dish (name, price, description, image, category_id, status, create_time, update_time, create_user, update_user) " +
            "values (#{name}, #{price}, #{description}, #{image}, #{categoryId}, #{status}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser})")
    void insertDish(Dish dish);

    /**
     * 插入菜品口味数据
     * @param flavor
     */
    @Insert("insert into dish_flavor (dish_id, name, value) " +
            "values (#{dishId}, #{name}, #{value})")
    void insertDishFlavor(DishFlavor flavor);

    /**
     * 菜品分页查询
     * @param dishPageQueryDTO
     */
    List<DishVO> pageQuery(DishPageQueryDTO dishPageQueryDTO);

    /**
     * 根据分类id查询菜品
     * @param categoryId
     * @return
     */
    @Select("select * from dish where category_id = #{categoryId}")
    List<Dish> getByCategoryId(Long categoryId);

    /**
     * 批量删除菜品
     * @param ids
     */
    void deleteDishes(@Param("ids") List<Long> ids);

    /**
     * 批量删除菜品口味
     * @param ids
     */
    void deleteDishFlavors(@Param("ids") List<Long> ids);

    /**
     * 根据id查询菜品
     * @param id
     * @return
     */
    DishVO getById(Long id);

    /**
     * 根据菜品id查询口味
     * @param id
     * @return
     */
    @Select("select * from dish_flavor where dish_id = #{id}")
    List<DishFlavor> getDishFlavorsByDishId(Long id);

    /**
     * 更新菜品
     * @param dish
     */
    void update(Dish dish);

    /**
     * 根据条件查询菜品（C端使用，可过滤分类和起售状态）
     * @param dish
     * @return
     */
    List<Dish> list(Dish dish);

    /**
     * 查询起售和停售的菜品数量
     * @return
     */
    @Select("select " +
            "ifnull(sum(case when status = 1 then 1 else 0 end), 0) as sold, " +
            "ifnull(sum(case when status = 0 then 1 else 0 end), 0) as discontinued " +
            "from dish")
    DishOverViewVO getDishSaleAndDiscontinued();
}
