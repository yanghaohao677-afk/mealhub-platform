package com.mealhub.mapper;

import com.mealhub.entity.ShoppingCart;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ShoppingCartMapper {

    /**
     * 新增购物车
     * @param shoppingCart
     */
    void insert(ShoppingCart shoppingCart);

    /**
     * 根据用户ID和菜品ID查询购物车
     * @param userId
     * @param dishId
     */
    ShoppingCart getByUserIdAndDishId(@Param("userId") Long userId, @Param("dishId") Long dishId, @Param("dishFlavor") String dishFlavor);

    /**
     * 根据用户ID和套餐ID查询购物车
     * @param userId
     * @param setmealId
     */
    @Select("SELECT * FROM shopping_cart WHERE user_id = #{userId} AND setmeal_id = #{setmealId} LIMIT 1")
    ShoppingCart getByUserIdAndSetmealId(@Param("userId") Long userId, @Param("setmealId") Long setmealId);

    /**
     * 根据用户ID查询购物车
     * @param userId
     */
    @Select("SELECT * FROM shopping_cart WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<ShoppingCart> getByUserId(Long userId);

    /**
     * 根据用户ID删除购物车（清空购物车）
     * @return 受影响行数，可用于"认领"判断：0 表示购物车已被并发请求消费
     */
    @Delete("DELETE FROM shopping_cart WHERE user_id = #{userId}")
    int deleteByUserId(Long userId);

    /**
     * 根据ID删除购物车
     * @param id
     */
    @Delete("DELETE FROM shopping_cart WHERE id = #{id}")
    void deleteById(Long id);

    /**
     * 增加购物车数量
     * @param id
     */
    @Update("UPDATE shopping_cart SET number = number + 1 WHERE id = #{id}")
    void increaseNumber(@Param("id") Long id);

    /**
     * 减少购物车数量
     * @param id
     */
    @Update("UPDATE shopping_cart SET number = number - 1 WHERE id = #{id} AND number > 1")
    int decreaseNumber(@Param("id") Long id);
}
