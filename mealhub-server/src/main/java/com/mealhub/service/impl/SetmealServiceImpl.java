package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.annotation.AutoFill;
import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.SetmealDTO;
import com.mealhub.dto.SetmealPageQueryDTO;
import com.mealhub.entity.Setmeal;
import com.mealhub.entity.SetmealDish;
import com.mealhub.enumeration.OperationType;
import com.mealhub.exception.BaseException;
import com.mealhub.exception.CategoryNotFoundException;
import com.mealhub.exception.SetmealNameAlreadyExistsException;
import com.mealhub.mapper.CategoryMapper;
import com.mealhub.mapper.DishMapper;
import com.mealhub.mapper.SetmealMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.SetmealService;
import com.mealhub.vo.DishItemVO;
import com.mealhub.vo.SetmealVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class SetmealServiceImpl implements SetmealService {

    private static final String KEY_PREFIX = "setmeal:enableList:";
    private static final String KEY_PREFIX_INTER = "setmeal:dish:enableList:";
    //categoryId 为空表示"全部套餐"视图，缓存 key 归一化，避免 null 键无法被业务变更清理
    private static final String ALL_CATEGORY = "all";

    @Autowired
    private SetmealMapper setmealMapper;
    @Autowired
    private CategoryMapper categoryMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 新增套餐
     * @param setmealDTO
     */
    @Transactional
    @AutoFill(value = OperationType.INSERT)
    @Override
    public void save(SetmealDTO setmealDTO) {
        //判断分类id是否存在
        if(categoryMapper.getById(setmealDTO.getCategoryId()) == null) {
            throw new CategoryNotFoundException(MessageConstant.CATEGORY_NOT_FOUND);
        }
        //判断当前套餐名称是否已存在
        if(setmealMapper.getByName(setmealDTO.getName()) != null) {
            throw new SetmealNameAlreadyExistsException(MessageConstant.SETMEAL_NAME_ALREADY_EXISTS);
        }
        //判断套餐是否关联了菜品（套餐必须至少包含一个菜品）
        if(setmealDTO.getSetmealDishes() == null || setmealDTO.getSetmealDishes().isEmpty()) {
            throw new BaseException(MessageConstant.SETMEAL_NOT_BIND_DISH);
        }
        //插入和维护套餐表
        Setmeal setmeal = new Setmeal();
        BeanUtils.copyProperties(setmealDTO, setmeal);
        //手动设置确认状态为停售
        setmeal.setStatus(StatusConstant.DISABLE);
        setmealMapper.insert(setmeal);
        //插入和维护套餐和菜品的关联表
        Long setmealId = setmeal.getId();
        for(SetmealDish setmealDish : setmealDTO.getSetmealDishes()) {
            setmealDish.setSetmealId(setmealId);
            setmealMapper.insertSetmealDish(setmealDish);
        }
        //依赖新增即停售，故无需清缓存
    }

    /**
     * 套餐分页查询
     */
    @Override
    public PageResult pageQuery(SetmealPageQueryDTO setmealPageQueryDTO) {
        //启动分页查询
        PageHelper.startPage(setmealPageQueryDTO.getPage(), setmealPageQueryDTO.getPageSize());
        //执行分页查询
        Page<SetmealVO> page = (Page<SetmealVO>) setmealMapper.pageQuery(setmealPageQueryDTO);
        //返回结果
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 批量删除套餐
     */
    @Transactional
    @Override
    public void delete(List<Long> ids) {
        //判断ids是否为空
        if (ids == null || ids.size() == 0) {
            throw new BaseException(MessageConstant.SETMEAL_NOT_FOUND);
        }
        //Set 集合存储已删除的套餐关联的分类id
        Set<Long> categoryIds = new HashSet<>();
        for(Long id : ids) {
            SetmealVO setmealVO = setmealMapper.getById(id);
            //判断套餐是否存在
            if (setmealVO == null) {
                throw new BaseException(MessageConstant.SETMEAL_NOT_FOUND);
            }
            //判断当前套餐是否起售（起售中的）
            if (StatusConstant.ENABLE.equals(setmealVO.getStatus())) {
                throw new BaseException(MessageConstant.SETMEAL_ON_SALE);
            }
            categoryIds.add(setmealVO.getCategoryId());
        }
        //删除套餐
        setmealMapper.deleteSetmeals(ids);
        //删除套餐和菜品的关联数据
        setmealMapper.deleteSetmealDishes(ids);

        //删除缓存
        //在高并发的情况下存在即便使用事务管理：
        //在数据库数据更改后，缓存没有立即删除前，有请求过来，就会从缓存中获取数据，就会导致脏数据的问题
        //在当前的场景下，这个问题暂时忽略

        //删除所有已删除套餐关联的分类缓存和菜品缓存
        for (Long categoryId : categoryIds)
            cleanSetmealCache(categoryId);
        for(Long id : ids)
            cleanDishItemCache(id);
    }

    /**
     * 根据id查询套餐
     */
    @Override
    public SetmealVO getById(Long id) {
        //根据id查询套餐
        SetmealVO setmealVO = setmealMapper.getById(id);
        if(setmealVO == null){
            throw new BaseException(MessageConstant.SETMEAL_NOT_FOUND);
        }
        //查询套餐关联的菜品
        List<SetmealDish> setmealDishes = setmealMapper.getSetmealDishes(id);
        setmealVO.setSetmealDishes(setmealDishes);
        return setmealVO;
    }

    /**
     * 修改套餐
     */
    @Transactional
    @AutoFill(value = OperationType.UPDATE)
    @Override
    public void update(SetmealDTO setmealDTO) {
        //先拿住旧套餐关联的分类id
        SetmealVO oldSetmealVO = setmealMapper.getById(setmealDTO.getId());
        //判断套餐是否存在
        if (oldSetmealVO == null) {
            throw new BaseException(MessageConstant.SETMEAL_NOT_FOUND);
        }
        //判断分类id是否存在
        if (categoryMapper.getById(setmealDTO.getCategoryId()) == null) {
            throw new CategoryNotFoundException(MessageConstant.CATEGORY_NOT_FOUND);
        }
        //判断当前套餐名称是否已被其他套餐占用
        Setmeal sameName = setmealMapper.getByName(setmealDTO.getName());
        if (sameName != null && !sameName.getId().equals(setmealDTO.getId())) {
            throw new SetmealNameAlreadyExistsException(MessageConstant.SETMEAL_NAME_ALREADY_EXISTS);
        }
        //判断套餐是否关联了菜品（套餐必须至少包含一个菜品）
        if (setmealDTO.getSetmealDishes() == null || setmealDTO.getSetmealDishes().isEmpty()) {
            throw new BaseException(MessageConstant.SETMEAL_NOT_BIND_DISH);
        }
        //更新套餐
        Setmeal setmeal = new Setmeal();
        BeanUtils.copyProperties(setmealDTO, setmeal);
        setmealMapper.update(setmeal);
        //删除旧套餐餐品关联表数据
        setmealMapper.deleteSetmealDishes(Collections.singletonList(setmealDTO.getId()));
        //新增新套餐餐品关联表数据
        Long setmealId = setmealDTO.getId();
        for (SetmealDish setmealDish : setmealDTO.getSetmealDishes()) {
            setmealDish.setSetmealId(setmealId);
            setmealMapper.insertSetmealDish(setmealDish);
        }
        //直接删除新旧分类下的缓存
        cleanSetmealCache(oldSetmealVO.getCategoryId());
        cleanSetmealCache(setmealDTO.getCategoryId());
        //删除套餐关联的菜品缓存
        cleanDishItemCache(setmealDTO.getId());
    }

    /**
     * 修改套餐状态
     */
    @Transactional
    @Override
    public void updateStatus(Long id, Integer status) {
        //判断status是否合法
        if(!StatusConstant.DISABLE.equals(status) && !StatusConstant.ENABLE.equals(status)) {
            throw new BaseException(MessageConstant.STATUS_INVALID);
        }
        SetmealVO setmealVO = setmealMapper.getById(id);
        //判断套餐是否存在
        if(setmealVO == null) {
            throw new BaseException(MessageConstant.SETMEAL_NOT_FOUND);
        }
        //套餐中包含停售的菜品则不能起售
        if (StatusConstant.ENABLE.equals(status)
                && setmealMapper.getSetmealDishes(id).
                stream().anyMatch(setmealDish ->
                        StatusConstant.DISABLE.equals(dishMapper.getById(setmealDish.getDishId()).getStatus()))) {
            throw new BaseException(MessageConstant.SETMEAL_ENABLE_FAILED);
        }
        Setmeal setmeal = Setmeal.builder()
                .id(id)
                .status(status)
                .updateTime(LocalDateTime.now())
                .updateUser(BaseContext.getCurrentId())
                .build();
        setmealMapper.update(setmeal);
        //删除当前更新的套餐关联的分类缓存（不管当前套餐启停售）
        cleanSetmealCache(setmealVO.getCategoryId());
        //删除当前更新的套餐关联的菜品缓存
        cleanDishItemCache(id);
    }

    /**
     * 根据条件查询套餐
     * @param setmeal
     * @return
     */
    @Override
    public List<Setmeal> list(Setmeal setmeal) {
        //1.先查询缓存
        String key = KEY_PREFIX + (setmeal.getCategoryId() == null ? ALL_CATEGORY : setmeal.getCategoryId());
        List<Setmeal> setmealList = (List<Setmeal>) redisTemplate.opsForValue().get(key);
        if (setmealList != null) {
            return setmealList;
        }
        //2.如果缓存中没有，则查询数据库并回显到缓存
        setmealList = setmealMapper.list(setmeal);
        redisTemplate.opsForValue().set(key, setmealList, 1, TimeUnit.HOURS);
        //3.返回结果
        return setmealList;
    }

    /**
     * 根据套餐id查询菜品
     * @param id
     * @return
     */
    @Override
    public List<DishItemVO> getDishItemById(Long id) {
        //1.先查询缓存
        String key = KEY_PREFIX_INTER + id;
        List<DishItemVO> dishItemVOList = (List<DishItemVO>) redisTemplate.opsForValue().get(key);
        if (dishItemVOList != null) {
            return dishItemVOList;
        }
        //2.如果缓存中没有，则查询数据库并回显到缓存
        dishItemVOList = setmealMapper.getDishItemBySetmealId(id);
        redisTemplate.opsForValue().set(key, dishItemVOList, 1, TimeUnit.HOURS);
        return dishItemVOList;
    }

    /**
     * 删除套餐关联的分类缓存
     * @param categoryId
     */
    @Override
    public void cleanSetmealCache(Long categoryId) {
        //任一分类的套餐变更都会影响"全部"视图，故同时清理归一化后的 null 键
        redisTemplate.delete(KEY_PREFIX + (categoryId == null ? ALL_CATEGORY : categoryId));
        redisTemplate.delete(KEY_PREFIX + ALL_CATEGORY);
    }

    /**
     * 删除套餐关联的菜品缓存
     * @param setmealId
     */
    @Override
    public void cleanDishItemCache(Long setmealId) {
        redisTemplate.delete(KEY_PREFIX_INTER + setmealId);
    }
}
