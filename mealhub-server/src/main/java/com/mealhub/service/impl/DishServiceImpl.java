package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.annotation.AutoFill;
import com.mealhub.cache.MenuCacheKeys;
import com.mealhub.cache.MenuCacheService;
import com.mealhub.cache.MenuCacheTtl;
import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.DishDTO;
import com.mealhub.dto.DishPageQueryDTO;
import com.mealhub.entity.Dish;
import com.mealhub.entity.Setmeal;
import com.mealhub.enumeration.OperationType;
import com.mealhub.exception.BaseException;
import com.mealhub.exception.CategoryNotFoundException;
import com.mealhub.exception.DishNotFoundException;
import com.mealhub.mapper.CategoryMapper;
import com.mealhub.mapper.DishMapper;
import com.mealhub.mapper.SetmealMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.DishService;
import com.mealhub.service.SetmealService;
import com.mealhub.vo.DishVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class DishServiceImpl implements DishService {

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private CategoryMapper categoryMapper;
    @Autowired
    private SetmealMapper setmealMapper;
    /** 菜单缓存统一入口：TTL、空值缓存、本地重建锁、事务后删除都由它处理。 */
    @Autowired
    private MenuCacheService menuCacheService;
    @Autowired
    private SetmealService setmealService;

    /**
     * 新增菜品
     * @param dishDTO
     */
    @Transactional
    @AutoFill(value = OperationType.INSERT)
    @Override
    public void save(DishDTO dishDTO) {
        //判断当前分类是否存在
        if(categoryMapper.getById(dishDTO.getCategoryId()) == null){
            throw new CategoryNotFoundException(MessageConstant.CATEGORY_NOT_FOUND);
        }
        //加入菜品到菜品表
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dish.setStatus(StatusConstant.DISABLE);
        dishMapper.insertDish(dish);
        //先获取当前菜品的id
        Long dishId = dish.getId();
        //遍历当前菜品的口味数据列表，设置当前菜品id并加入到菜品表中
        if(dishDTO.getFlavors() != null) {
            dishDTO.getFlavors().stream().forEach(flavor -> {
                flavor.setDishId(dishId);
                dishMapper.insertDishFlavor(flavor);
            });
        }
        //依赖新增即停售，故无需清缓存
    }

    /**
     * 菜品分页查询
     * @param dishPageQueryDTO
     */
    @Override
    public PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO) {
        PageHelper.startPage(dishPageQueryDTO.getPage(), dishPageQueryDTO.getPageSize());
        Page<DishVO> page = (Page<DishVO>) dishMapper.pageQuery(dishPageQueryDTO);
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 根据分类id查询菜品
     * @param categoryId
     * @return
     */
    @Override
    public List<Dish> getByCategoryId(Long categoryId) {
        if (categoryId == null) {
            throw new IllegalArgumentException("分类id不能为空");
        }
        return dishMapper.getByCategoryId(categoryId);
    }

    /**
     * 批量删除菜品
     * @param ids
     */
    @Transactional
    @Override
    public void deleteBatch(List<Long> ids) {
        //判断ids是否为空
        if (ids == null || ids.size() == 0) {
            throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
        }
        //获得菜品中符合删除条件的分类id
        Set<Long> categoryIds = new HashSet<>();
        for(Long id : ids){
            DishVO dishVO = dishMapper.getById(id);
            //判断菜品是否存在
            if(dishVO == null)
                throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
            //判断菜品是否起售（起售中的菜品无法删除）
            if(StatusConstant.ENABLE.equals(dishVO.getStatus()))
                throw new BaseException(MessageConstant.DISH_ON_SALE);
            //菜品关联了套餐，无法删除
            List<Setmeal> setmealList = setmealMapper.getByDishId(id);
            if(setmealList != null && setmealList.size() > 0)
                throw new BaseException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
            categoryIds.add(dishVO.getCategoryId());
        }
        //删除菜品
        dishMapper.deleteDishes(ids);
        //删除菜品口味
        dishMapper.deleteDishFlavors(ids);

        //删除缓存
        //在高并发的情况下存在即便使用事务管理：
        //在数据库数据更改后，缓存没有立即删除前，有请求过来，就会从缓存中获取数据，就会导致脏数据的问题
        //在当前的场景下，这个问题暂时忽略

        //不能在上面的循环中每次查询一个菜品就删除对应分类下的缓存
        //如果有一个不满足删除条件，则抛出异常
        //@Transactional只管JDBC事务，不能保证Redis事务的原子性
        //走到这才说明菜品全部可以删除并且已经被数据库删除
        //此时才能删除对应分类下所有菜品的缓存
        for(Long categoryId : categoryIds){
            cleanDishCache(categoryId);
        }
    }

    /**
     * 根据id查询菜品
     */
    @Override
    public DishVO getById(Long id) {
        DishVO dishVO = dishMapper.getById(id);
        if(dishVO == null)
            throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
        dishVO.setFlavors(dishMapper.getDishFlavorsByDishId(id));
        return dishVO;
    }

    /**
     * 修改菜品
     */
    @Transactional
    @AutoFill(value = OperationType.UPDATE)
    @Override
    public void update(DishDTO dishDTO) {
        //判断菜品是否存在
        //oldDishVO：存的是旧的菜品信息，包括categoryId
        DishVO oldDishVO = dishMapper.getById(dishDTO.getId());
        if(oldDishVO == null){
            throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
        }
        //判断菜品所属的分类是否存在
        if(categoryMapper.getById(dishDTO.getCategoryId()) == null){
            throw new CategoryNotFoundException(MessageConstant.CATEGORY_NOT_FOUND);
        }
        Dish dish = new Dish();
        //dish：存的是要更新的菜品信息，包括categoryId
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.update(dish);
        //先删除当前菜品的口味数据
        dishMapper.deleteDishFlavors(Collections.singletonList(dishDTO.getId()));
        //遍历当前菜品的口味数据列表，设置当前菜品id并加入到菜品表中
        if(dishDTO.getFlavors() != null) {
            dishDTO.getFlavors().stream().forEach(flavor -> {
                flavor.setDishId(dishDTO.getId());
                dishMapper.insertDishFlavor(flavor);
            });
        }
        //删除新旧菜品所属分类下的缓存
        cleanDishCache(oldDishVO.getCategoryId());
        cleanDishCache(dishDTO.getCategoryId());
        //菜品图片等展示信息被套餐明细引用，需级联清理所属套餐的菜品明细缓存
        List<Setmeal> relatedSetmeals = setmealMapper.getByDishId(dishDTO.getId());
        if (relatedSetmeals != null) {
            relatedSetmeals.forEach(setmeal -> setmealService.cleanDishItemCache(setmeal.getId()));
        }
    }

    /**
     * 启用禁用菜品
     */
    @Transactional
    @Override
    public void updateStatus(Integer status, Long id) {
        //判断状态是否合法
        if(!StatusConstant.DISABLE.equals(status) && !StatusConstant.ENABLE.equals(status))
            throw new BaseException(MessageConstant.STATUS_INVALID);
        //判断菜品是否存在
        DishVO oldDishVO = dishMapper.getById(id);
        if(oldDishVO == null)
            throw new DishNotFoundException(MessageConstant.DISH_NOT_FOUND);
        Dish dish = Dish.builder()
                        .id(id)
                        .status(status)
                        .updateTime(LocalDateTime.now())
                        .updateUser(BaseContext.getCurrentId())
                        .build();
        dishMapper.update(dish);
        //菜品停售，则级联停售其它关联的套餐（仅在停售方向触发）
        //存当前菜品关联的套餐所属分类的集合
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> setmealIds = new HashSet<>();
        if(StatusConstant.DISABLE.equals(status)){
            List<Setmeal> setmealList = setmealMapper.getByDishId(id);
            if(setmealList != null && setmealList.size() > 0) {
                setmealList.stream().forEach(setmeal -> {
                    setmeal.setStatus(StatusConstant.DISABLE);
                    setmeal.setUpdateTime(LocalDateTime.now());
                    setmeal.setUpdateUser(BaseContext.getCurrentId());
                    setmealMapper.update(setmeal);
                    categoryIds.add(setmeal.getCategoryId());
                    setmealIds.add(setmeal.getId());
                });
            }
        }
        //走到这对菜品和关联套餐的停售已经全部执行
        //先删除当前菜品所属分类下的缓存（不管停售起售都是更新）
        cleanDishCache(oldDishVO.getCategoryId());
        //删除当前菜品关联的套餐所属分类下的缓存（仅在起售 -> 停售触发）
        //因为如果当前菜品是从 停售 -> 起售，它之前关联过的所有套餐必定都是停售状态
        //停售的套餐是不会加入到缓存中的，所以这里不需要删除联级套餐对应分类下的缓存
        if(StatusConstant.DISABLE.equals(status)) {
            for (Long categoryId : categoryIds)
                setmealService.cleanSetmealCache(categoryId);
            for (Long setmealId : setmealIds)
                setmealService.cleanDishItemCache(setmealId);
        }
    }

    /**
     * 查询分类下起售菜品及口味，并走菜单缓存。
     *
     * <p>categoryId 为 null 表示全部菜品；非正数直接拒绝。
     * 缓存未命中时由 {@link MenuCacheService} 做同 key 单飞，再调用
     * {@link #loadDishWithFlavor(Dish)} 查数据库。</p>
     *
     * @param dish 查询条件（分类、起售状态）
     * @return 菜品及口味列表
     */
    @Override
    public List<DishVO> listWithFlavor(Dish dish){
        Long categoryId = dish.getCategoryId();
        if (categoryId != null && categoryId <= 0) {
            throw new BaseException("分类id不合法");
        }
        return menuCacheService.getOrLoad(
                MenuCacheKeys.dish(categoryId),
                MenuCacheTtl.dishSeconds(),
                MenuCacheTtl.emptySeconds(),
                () -> loadDishWithFlavor(dish)
        );
    }

    /**
     * 真正的数据库回源：先查菜品，再逐个补充口味。
     * 只在缓存未命中且当前线程拿到重建锁时调用，不做缓存读写。
     *
     * @param dish 查询条件
     * @return 菜品及口味列表；没有菜品时返回空列表
     */
    private List<DishVO> loadDishWithFlavor(Dish dish) {
        List<DishVO> dishVOList = new ArrayList<>();
        //缓存中没有则查询数据库
        List<Dish> dishList = dishMapper.list(dish);
        //再查询每个菜品关联的口味
        if(dishList == null || dishList.size() == 0){
            return dishVOList;
        }

        //菜品表查询结果不为空，继续查询每个菜品关联的口味
        for(Dish d : dishList){
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d, dishVO);
            //每次遍历一个菜品都去查它关联的口味记录
            dishVO.setFlavors(dishMapper.getDishFlavorsByDishId(d.getId()));
            dishVOList.add(dishVO);
        }
        return dishVOList;
    }

    /**
     * 清理菜品缓存：任一分类的菜品变更都会影响"全部"视图，故双删
     */
    /**
     * 事务提交后删除菜品缓存：当前分类视图 + “全部菜品”视图。
     * 任一分类的菜品变化都会影响“全部”视图，因此必须双删。
     *
     * @param categoryId 菜品所属分类
     */
    private void cleanDishCache(Long categoryId) {
        menuCacheService.evictAfterCommit(
                MenuCacheKeys.dish(categoryId),
                MenuCacheKeys.dish(null)
        );
    }
}
