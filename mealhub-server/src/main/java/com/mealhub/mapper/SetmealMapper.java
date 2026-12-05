package com.mealhub.mapper;

import com.mealhub.dto.SetmealDTO;
import com.mealhub.dto.SetmealPageQueryDTO;
import com.mealhub.entity.Setmeal;
import com.mealhub.entity.SetmealDish;
import com.mealhub.vo.DishItemVO;
import com.mealhub.vo.SetmealOverViewVO;
import com.mealhub.vo.SetmealVO;
import org.apache.ibatis.annotations.*;

import java.util.Collection;
import java.util.List;

@Mapper
public interface SetmealMapper {

    /**
     * 根据名称查询套餐
     * @param name
     * @return
     */
    @Select("select * from setmeal where name = #{name}")
    Setmeal getByName(String name);

    /**
     * 新增套餐
     * @param setmeal
     */
    @Options(keyProperty = "id", useGeneratedKeys = true)
    @Insert("insert into setmeal (name, category_id, price, status, description, image, create_time, update_time, create_user, update_user) " +
            "values (#{name}, #{categoryId}, #{price}, #{status}, #{description}, #{image}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser})")
    void insert(Setmeal setmeal);

    /**
     * 新增套餐和菜品的关联数据
     * @param setmealDish
     */
    @Insert("insert into setmeal_dish (setmeal_id, dish_id, name, price, copies) values (#{setmealId}, #{dishId}, #{name}, #{price}, #{copies})")
    void insertSetmealDish(SetmealDish setmealDish);

    List<SetmealVO> pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);

    /**
     * 根据id查询套餐
     * @param id
     * @return
     */
    SetmealVO getById(Long id);

    /**
     * 批量删除套餐
     * @param ids
     */
    void deleteSetmeals(@Param("ids") List<Long> ids);

    /**
     * 批量删除套餐和菜品的关联数据
     * @param ids
     */
    void deleteSetmealDishes(@Param("ids") List<Long> ids);

    /**
     * 根据id查询套餐和菜品的关联数据
     * @param id
     * @return
     */
    List<SetmealDish> getSetmealDishes(Long id);

    /**
     * 修改套餐
     * @param setmeal
     */
    void update(Setmeal setmeal);

    /**
     * 根据菜品id查询套餐
     * @param id
     * @return
     */
    List<Setmeal> getByDishId(Long id);

    /**
     * 根据分类id查询套餐
     * @param id
     * @return
     */
    @Select("select * from setmeal where category_id = #{id}")
    List<Setmeal> getByCategoryId(Long id);

    /**
     * 根据条件查询套餐
     * @param setmeal
     * @return
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据套餐id查询菜品
     * @param id
     * @return
     */
    List<DishItemVO> getDishItemBySetmealId(Long id);

    /**
     * 查询起售和停售的套餐数量
     * @return
     */
    @Select("select " +
            "ifnull(sum(case when status = 1 then 1 else 0 end), 0) as sold, " +
            "ifnull(sum(case when status = 0 then 1 else 0 end), 0) as discontinued " +
            "from setmeal")
    SetmealOverViewVO getSetmealSaleAndDiscontinued();
}
