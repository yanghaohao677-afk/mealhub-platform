package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.ShoppingCartDTO;
import com.mealhub.entity.ShoppingCart;
import com.mealhub.exception.*;
import com.mealhub.mapper.DishMapper;
import com.mealhub.mapper.SetmealMapper;
import com.mealhub.mapper.ShoppingCartMapper;
import com.mealhub.service.ShoppingCartService;
import com.mealhub.vo.DishVO;
import com.mealhub.vo.SetmealVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class ShoppingCartServiceImpl implements ShoppingCartService {

    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private SetmealMapper setmealMapper;

    /**
     * 添加购物车
     * @param shoppingCartDTO
     */
    @Transactional
    @Override
    public void add(ShoppingCartDTO shoppingCartDTO) {
        if(shoppingCartDTO.getSetmealId() == null && shoppingCartDTO.getDishId() == null) {
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_PARAM_ERROR);
        }
        //获取当前用户 id
        Long userId = BaseContext.getCurrentId();
        //判断添加的是菜品还是套餐
        if (shoppingCartDTO.getDishId() != null) {
            //添加的是菜品
            //判断该用户购物车下添加的菜品是否存在
            DishVO dishVO = dishMapper.getById(shoppingCartDTO.getDishId());
            if(dishVO == null)
                throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
            if(!StatusConstant.ENABLE.equals(dishVO.getStatus()))
                throw new DishNotFoundException(MessageConstant.DISH_NOT_ON_SALE);
            //口味归一化：null -> ""，与 DB 列 NOT NULL DEFAULT '' 对齐，保证唯一索引生效
            String dishFlavor = shoppingCartDTO.getDishFlavor() == null ? "" : shoppingCartDTO.getDishFlavor();
            //判断是否是第一次添加菜品
            ShoppingCart shoppingCart = shoppingCartMapper.getByUserIdAndDishId(userId, shoppingCartDTO.getDishId(), dishFlavor);
            //如果购物车中不存在该菜品，则新增
            if (shoppingCart == null) {
                //新增
                shoppingCart = ShoppingCart.builder()
                        .name(dishVO.getName())
                        .dishId(dishVO.getId())
                        .userId(userId)
                        .number(1)
                        .amount(dishVO.getPrice())
                        .image(dishVO.getImage())
                        .dishFlavor(dishFlavor)
                        .createTime(LocalDateTime.now())
                        .build();
                shoppingCartMapper.insert(shoppingCart);
            } else {
                //购物车中存在该菜品，则数量加一
                shoppingCartMapper.increaseNumber(shoppingCart.getId());
            }
        } else {
            //添加的是套餐
            //判断该用户购物车下添加的套餐是否存在
            SetmealVO setmealVO = setmealMapper.getById(shoppingCartDTO.getSetmealId());
            if(setmealVO == null)
                throw new SetmealNotFoundException(MessageConstant.SETMEAL_NOT_FOUND);
            if(!StatusConstant.ENABLE.equals(setmealVO.getStatus()))
                throw new SetmealNotFoundException(MessageConstant.SETMEAL_NOT_ON_SALE);
            //判断是否是第一次添加套餐
            ShoppingCart shoppingCart = shoppingCartMapper.getByUserIdAndSetmealId(userId, shoppingCartDTO.getSetmealId());
            //如果购物车中不存在该套餐，则新增
            if (shoppingCart == null) {
                //新增
                shoppingCart = ShoppingCart.builder()
                        .name(setmealVO.getName())
                        .setmealId(setmealVO.getId())
                        .userId(userId)
                        .number(1)
                        .amount(setmealVO.getPrice())
                        .image(setmealVO.getImage())
                        .createTime(LocalDateTime.now())
                        .build();
                shoppingCartMapper.insert(shoppingCart);
            } else {
                //购物车中存在该套餐，则数量加一
                shoppingCartMapper.increaseNumber(shoppingCart.getId());
            }
        }
    }

    /**
     * 查看购物车
     */
    @Override
    public List<ShoppingCart> list() {
        return shoppingCartMapper.getByUserId(BaseContext.getCurrentId());
    }

    /**
     * 清空购物车
     */
    @Override
    public void clean() {
        shoppingCartMapper.deleteByUserId(BaseContext.getCurrentId());
    }

    /**
     * 删除购物车中一个商品
     */
    @Transactional
    @Override
    public void sub(ShoppingCartDTO shoppingCartDTO) {
        if(shoppingCartDTO.getSetmealId() == null && shoppingCartDTO.getDishId() == null) {
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_PARAM_ERROR);
        }
        Long userId = BaseContext.getCurrentId();
        if(shoppingCartDTO.getDishId() != null){
            //该商品为菜品
            //判断该商品是否在购物车中
            String dishFlavor = shoppingCartDTO.getDishFlavor() == null ? "" : shoppingCartDTO.getDishFlavor();
            ShoppingCart shoppingCart = shoppingCartMapper.getByUserIdAndDishId(userId, shoppingCartDTO.getDishId(), dishFlavor);
            if(shoppingCart == null)
                throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_NOT_FOUND);
            //原子减一；若已为 1 则删除该行，避免 number=0 的孤儿
            //decreaseNumber 返回受影响行数：1=UPDATE 成功（数量>1），0=未命中（数量已为 1，需删除该行）
            if(shoppingCartMapper.decreaseNumber(shoppingCart.getId()) == 0){
                shoppingCartMapper.deleteById(shoppingCart.getId());
            }
        }else{
            //该商品为套餐
            //判断该商品是否在购物车中
            ShoppingCart shoppingCart = shoppingCartMapper.getByUserIdAndSetmealId(userId, shoppingCartDTO.getSetmealId());
            if(shoppingCart == null)
                throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_NOT_FOUND);
            //原子减一；若已为 1 则删除该行，避免 number=0 的孤儿
            //decreaseNumber 返回受影响行数：1=UPDATE 成功（数量>1），0=未命中（数量已为 1，需删除该行）
            if(shoppingCartMapper.decreaseNumber(shoppingCart.getId()) == 0){
                shoppingCartMapper.deleteById(shoppingCart.getId());
            }
        }
    }
}
