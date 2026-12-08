package com.mealhub.cache;

import com.mealhub.constant.MessageConstant;

/**
 * 菜单缓存 key 的统一构造入口。
 *
 * <p>保留原有 key 命名，避免部署后已有缓存全部失效；本地重建锁的 key
 * 由 {@link MenuCacheService} 单独拼接，不混入业务缓存前缀。</p>
 */
public final class MenuCacheKeys {

    /** 保留原有前缀，避免升级后已有缓存全部失效。 */
    private static final String CATEGORY_PREFIX = "category:enableList:";
    private static final String DISH_PREFIX = "dish:enableList:";
    private static final String SETMEAL_PREFIX = "setmeal:enableList:";
    private static final String SETMEAL_DISH_PREFIX = "setmeal:dish:enableList:";
    /** 菜品/套餐分类为空时使用的“全部”后缀。 */
    private static final String ALL_CATEGORY = "all";

    /** 工具类不允许实例化。 */
    private MenuCacheKeys() {
    }

    /**
     * 分类列表 key。type 为 null 时按“全部”处理。
     *
     * @param type 分类类型，0 表示全部
     * @return Redis key
     */
    public static String category(Integer type) {
        return CATEGORY_PREFIX + (type == null ? MessageConstant.ALL_TYPE : type);
    }

    /**
     * 菜品列表 key。categoryId 为 null 时表示“全部菜品”。
     *
     * @param categoryId 分类 id，null 表示全部
     * @return Redis key
     */
    public static String dish(Long categoryId) {
        return DISH_PREFIX + (categoryId == null ? ALL_CATEGORY : categoryId);
    }

    /**
     * 套餐列表 key。categoryId 为 null 时表示“全部套餐”。
     *
     * @param categoryId 分类 id，null 表示全部
     * @return Redis key
     */
    public static String setmeal(Long categoryId) {
        return SETMEAL_PREFIX + (categoryId == null ? ALL_CATEGORY : categoryId);
    }

    /**
     * 套餐明细 key。
     *
     * @param setmealId 套餐 id
     * @return Redis key
     */
    public static String setmealDish(Long setmealId) {
        return SETMEAL_DISH_PREFIX + setmealId;
    }
}
