package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.annotation.AutoFill;
import com.mealhub.cache.MenuCacheKeys;
import com.mealhub.cache.MenuCacheService;
import com.mealhub.cache.MenuCacheTtl;
import com.mealhub.constant.MessageConstant;
import com.mealhub.constant.StatusConstant;
import com.mealhub.dto.CategoryDTO;
import com.mealhub.dto.CategoryPageQueryDTO;
import com.mealhub.entity.Category;
import com.mealhub.enumeration.OperationType;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CategoryMapper;
import com.mealhub.mapper.DishMapper;
import com.mealhub.mapper.SetmealMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.CategoryService;
import com.mealhub.service.DishService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryServiceImpl implements CategoryService {

    @Autowired
    private CategoryMapper categoryMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private SetmealMapper setmealMapper;
    /** 菜单缓存统一入口：TTL、空值缓存、本地重建锁、事务后删除都由它处理。 */
    @Autowired
    private MenuCacheService menuCacheService;

    /**
     * 新增分类
     * @param categoryDTO
     */
    @Override
    @AutoFill(value = OperationType.INSERT)
    @Transactional
    public void add(CategoryDTO categoryDTO) {
        //名称重复性检验
        Category category = categoryMapper.getByName(categoryDTO.getName());
        if (category != null) {
            throw new BaseException("分类名称重复");
        }
        category = new Category();
        BeanUtils.copyProperties(categoryDTO, category);
        category.setStatus(StatusConstant.ENABLE);
        categoryMapper.insert(category);
        //删除缓存
        //在高并发的情况下存在即便使用事务管理：
        //在数据库数据更改后，缓存没有立即删除前，有请求过来，就会从缓存中获取数据，就会导致脏数据的问题
        //在当前的场景下，这个问题暂时忽略
        deleteCacheByType(category.getType());
    }

    /**
     * 修改分类
     * @param categoryDTO
     */
    @Override
    @AutoFill(value = OperationType.UPDATE)
    @Transactional
    public void update(CategoryDTO categoryDTO) {
        //id为空时，抛出异常
        if (categoryDTO.getId() == null) {
            throw new BaseException("分类id不能为空");
        }
        //取出旧分类
        Category oldCategory = categoryMapper.getById(categoryDTO.getId());
        if (oldCategory == null) {
            throw new BaseException("分类不存在");
        }
        //名称重复性检验
        Category category = categoryMapper.getByName(categoryDTO.getName());
        //查出来为空或者id相同，则不重复，放行
        if (category != null && !category.getId().equals(categoryDTO.getId())) {
            throw new BaseException("分类名称重复");
        }
        category = new Category();
        BeanUtils.copyProperties(categoryDTO, category);
        categoryMapper.update(category);
        //删除缓存
        deleteCacheByType(category.getType());
        //如果分类类型修改了，需要删除旧的类型的缓存
        deleteCacheByType(oldCategory.getType());
    }

    /**
     * 修改分类状态
     * @param category
     */
    @Override
    @AutoFill(value = OperationType.UPDATE)
    @Transactional
    public void updateStatus(Category category) {
        if(category.getId() == null
            || (!StatusConstant.ENABLE.equals(category.getStatus())
                && !StatusConstant.DISABLE.equals(category.getStatus()))
        ) {
            throw new BaseException("状态值不合法");
        }
        //先根据id查询分类
        Category updatedCategory = categoryMapper.getById(category.getId());
        if(updatedCategory == null){
            throw new BaseException("分类不存在");
        }
        categoryMapper.update(category);
        //删除缓存
        deleteCacheByType(updatedCategory.getType());
    }

    /**
     * 删除分类
     * @param id
     */
    @Override
    @Transactional
    public void deleteById(Long id) {
        //先拿到要删除的分类
        Category category = categoryMapper.getById(id);
        if(category == null) {
            throw new BaseException("分类不存在");
        }
        //当前分类是否关联菜品或套餐
        if(!dishMapper.getByCategoryId(id).isEmpty()) {
            throw new BaseException(MessageConstant.CATEGORY_BE_RELATED_BY_DISH);
        }
        if(!setmealMapper.getByCategoryId(id).isEmpty()) {
            throw new BaseException(MessageConstant.CATEGORY_BE_RELATED_BY_SETMEAL);
        }
        categoryMapper.deleteById(id);
        //删除缓存
        deleteCacheByType(category.getType());
    }

    /**
     * 分页查询分类
     * @param categoryPageQueryDTO
     * @return
     */
    @Override
    public PageResult page(CategoryPageQueryDTO categoryPageQueryDTO) {
        //1.开启分页（PageHelper会拦截紧接着的那一条sql，自动加上LIMIT）
        PageHelper.startPage(categoryPageQueryDTO.getPage(), categoryPageQueryDTO.getPageSize());
        //2调用Mapper查询
        Page<Category> page = (Page<Category>) categoryMapper.pageQuery(categoryPageQueryDTO);
        //封装返回结果
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 动态查询分类
     * @param type
     * @return
     */
    @Override
    public List<Category> list(Integer type) {
        return categoryMapper.list(type);
    }

    /**
     * 查询起售分类，并走菜单缓存。
     *
     * <p>type 只允许 null/0（全部）/1/2；空结果使用短 TTL，缓存重建由
     * {@link MenuCacheService} 做同 key 单飞保护。</p>
     *
     * @param type 分类类型，null 或 0 表示全部
     * @return 起售分类列表
     */
    @Override
    public List<Category> listAble(Integer type) {
        if (type != null
                && !MessageConstant.ALL_TYPE.equals(type)
                && !Integer.valueOf(1).equals(type)
                && !Integer.valueOf(2).equals(type)) {
            throw new BaseException("分类类型不合法");
        }
        Integer cacheType = type != null ? type : MessageConstant.ALL_TYPE;
        return menuCacheService.getOrLoad(
                MenuCacheKeys.category(cacheType),
                MenuCacheTtl.categorySeconds(),
                MenuCacheTtl.emptySeconds(),
                () -> categoryMapper.listAble(!cacheType.equals(MessageConstant.ALL_TYPE) ? cacheType : null)
        );
    }

    /**
     * 事务提交后删除指定类型和“全部”视图的分类缓存。
     * 分类写操作可能同时影响原类型和新类型，因此调用方会分别清理。
     *
     * @param type 分类类型
     */
    private void deleteCacheByType(Integer type) {
        menuCacheService.evictAfterCommit(
                MenuCacheKeys.category(type),
                MenuCacheKeys.category(MessageConstant.ALL_TYPE)
        );
    }
}
