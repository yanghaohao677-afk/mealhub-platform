package com.mealhub.cache;

import com.mealhub.constant.MessageConstant;

/**
 * 菜单缓存 key 的统一构造入口。
 *
 * <p>保留原有 key 命名，避免部署后已有缓存全部失效；仅新增本地重建锁前缀。</p>
 */
public final class MenuCacheKeys {

    private static final String CATEGORY_PREFIX = "category:enableList:";
    private static final String DISH_PREFIX = "dish:enableList:";
    private static final String SETMEAL_PREFIX = "setmeal:enableList:";
    private static final String SETMEAL_DISH_PREFIX = "setmeal:dish:enableList:";
    private static final String ALL_CATEGORY = "all";

    private MenuCacheKeys() {
    }

    /**
     * 分类列表 key。type 为 null 时按“全部”处理。
     */
    public static String category(Integer type) {
        return CATEGORY_PREFIX + (type == null ? MessageConstant.ALL_TYPE : type);
    }

    /**
     * 菜品列表 key。categoryId 为 null 时表示“全部菜品”。
     */
    public static String dish(Long categoryId) {
        return DISH_PREFIX + (categoryId == null ? ALL_CATEGORY : categoryId);
    }

    /**
     * 套餐列表 key。categoryId 为 null 时表示“全部套餐”。
     */
    public static String setmeal(Long categoryId) {
        return SETMEAL_PREFIX + (categoryId == null ? ALL_CATEGORY : categoryId);
    }

    /**
     * 套餐明细 key。
     */
    public static String setmealDish(Long setmealId) {
        return SETMEAL_DISH_PREFIX + setmealId;
    }
}
