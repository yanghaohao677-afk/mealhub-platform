package com.mealhub.cache;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 菜单缓存 TTL 策略。
 *
 * <p>正常数据按业务设置不同的基础区间，并做随机抖动，避免同一批 key 集中失效。
 * 空结果使用更短 TTL，防止无效 ID 长时间占用缓存。</p>
 */
public final class MenuCacheTtl {

    /** 分类数据变化较少，TTL 稍长；上下限用于随机抖动。 */
    private static final long CATEGORY_MIN_SECONDS = 30 * 60L;
    private static final long CATEGORY_MAX_SECONDS = 40 * 60L;
    /** 菜品可被运营频繁修改，TTL 略短。 */
    private static final long DISH_MIN_SECONDS = 20 * 60L;
    private static final long DISH_MAX_SECONDS = 30 * 60L;
    /** 套餐与套餐明细跟随套餐变更，使用与菜品相近的区间。 */
    private static final long SETMEAL_MIN_SECONDS = 20 * 60L;
    private static final long SETMEAL_MAX_SECONDS = 30 * 60L;
    private static final long SETMEAL_DISH_MIN_SECONDS = 20 * 60L;
    private static final long SETMEAL_DISH_MAX_SECONDS = 30 * 60L;
    /** 空结果使用短 TTL，防止无效 ID 长时间占用缓存。 */
    private static final long EMPTY_MIN_SECONDS = 60L;
    private static final long EMPTY_MAX_SECONDS = 90L;

    /** 工具类不允许实例化。 */
    private MenuCacheTtl() {
    }

    /**
     * 分类缓存随机 TTL。
     *
     * @return 30–40 分钟之间的秒数
     */
    public static long categorySeconds() {
        return random(CATEGORY_MIN_SECONDS, CATEGORY_MAX_SECONDS);
    }

    /**
     * 菜品缓存随机 TTL。
     *
     * @return 20–30 分钟之间的秒数
     */
    public static long dishSeconds() {
        return random(DISH_MIN_SECONDS, DISH_MAX_SECONDS);
    }

    /**
     * 套餐缓存随机 TTL。
     *
     * @return 20–30 分钟之间的秒数
     */
    public static long setmealSeconds() {
        return random(SETMEAL_MIN_SECONDS, SETMEAL_MAX_SECONDS);
    }

    /**
     * 套餐明细缓存随机 TTL。
     *
     * @return 20–30 分钟之间的秒数
     */
    public static long setmealDishSeconds() {
        return random(SETMEAL_DISH_MIN_SECONDS, SETMEAL_DISH_MAX_SECONDS);
    }

    /**
     * 空结果缓存随机 TTL。
     *
     * @return 60–90 秒之间的秒数
     */
    public static long emptySeconds() {
        return random(EMPTY_MIN_SECONDS, EMPTY_MAX_SECONDS);
    }

    /**
     * 返回 [minInclusive, maxExclusive) 之间的随机秒数。
     */
    private static long random(long minInclusive, long maxExclusive) {
        return ThreadLocalRandom.current().nextLong(minInclusive, maxExclusive);
    }
}
