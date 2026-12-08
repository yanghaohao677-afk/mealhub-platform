package com.mealhub.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * 菜单缓存的统一访问入口。
 *
 * <p>只服务分类、菜品、套餐、套餐明细四类缓存，不替换现有 RedisTemplate，
 * 也不承担店铺状态、订单超时队列等 Redis 用途。</p>
 *
 * <p>主要职责：</p>
 * <ol>
 *   <li>Cache-Aside 读取：先查 Redis，未命中再查数据库并回填。</li>
 *   <li>单 JVM 缓存重建互斥：同一 key 只允许一个线程查库，避免热点 key 击穿。</li>
 *   <li>空结果短 TTL：降低无效 ID 长期占缓存的风险。</li>
 *   <li>事务提交后删除缓存：避免数据库回滚或提交前删缓存导致的数据不一致。</li>
 *   <li>Redis 异常降级：短暂熔断后直接查库，避免请求长时间等待 Redis。</li>
 * </ol>
 */
@Component
@Slf4j
public class MenuCacheService {

    /** 等待同一 key 本地锁的最长时间；超时后不再阻塞，走短等待或数据库降级。 */
    private static final long LOCK_WAIT_MILLIS = 200L;
    /** 未拿到锁时，每次等待后重新检查缓存的时间间隔。 */
    private static final long LOCK_RETRY_SLEEP_MILLIS = 30L;
    /** 未拿到锁时最多重新检查缓存的次数。 */
    private static final int LOCK_RETRY_TIMES = 3;
    /** Redis 异常后的熔断窗口；窗口内直接查库，避免每个请求都等待 Redis 超时。 */
    private static final long REDIS_BACKOFF_MILLIS = 5000L;
    /** 事务提交后删除缓存的最大尝试次数。 */
    private static final int EVICT_ATTEMPTS = 3;
    /** 删除缓存失败后的重试间隔。 */
    private static final long EVICT_RETRY_SLEEP_MILLIS = 30L;

    /** 现有 RedisTemplate；沿用项目原有序列化配置，不另建连接。 */
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 按缓存 key 管理本地重建锁。
     * LockEntry 的 users 计数保证最后一个使用者释放后移除，避免 key 无限增长。
     */
    private final ConcurrentHashMap<String, LockEntry> localLocks = new ConcurrentHashMap<>();

    /**
     * Redis 短暂不可用时，在窗口内跳过缓存，直接回源数据库，避免每个请求都等待 Redis 超时。
     */
    private final AtomicLong redisUnavailableUntil = new AtomicLong(0L);

    /**
     * 注入项目现有的 RedisTemplate。
     *
     * @param redisTemplate 现有 Redis 模板
     */
    public MenuCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 读取菜单缓存；未命中时用同 key 的本地锁保护数据库回源。
     *
     * <p>执行顺序：缓存命中直接返回 → 未命中尝试获取同 key 本地锁 →
     * 拿到锁后二次检查缓存 → 仍未命中才调用 loader 查库 → 按结果是否为空选择 TTL 回填。
     * 未拿到锁时短暂等待并重查缓存，仍没有则降级直接调用 loader，避免无限等待。</p>
     *
     * <p>Redis 不可用时直接调用 loader；loader 异常会向上抛出，且不会写入空缓存。</p>
     *
     * @param key             缓存 key
     * @param ttlSeconds      非空结果 TTL（秒）
     * @param emptyTtlSeconds 空结果 TTL（秒）
     * @param loader          数据库回源逻辑
     * @param <T>             缓存值类型
     * @return 缓存或数据库中的结果
     */
    public <T> T getOrLoad(String key, long ttlSeconds, long emptyTtlSeconds, Supplier<T> loader) {
        if (!isRedisAvailable()) {
            return loader.get();
        }

        T cached = getQuietly(key);
        if (cached != null) {
            return cached;
        }
        if (!isRedisAvailable()) {
            return loader.get();
        }

        LockEntry entry = acquireLockEntry(key);
        boolean locked = false;
        try {
            locked = entry.lock.tryLock(LOCK_WAIT_MILLIS, TimeUnit.MILLISECONDS);
            if (locked) {
                // 双重检查：拿到锁之前可能已有其他线程完成重建
                cached = getQuietly(key);
                if (cached != null) {
                    return cached;
                }

                T value = loader.get();
                if (value != null) {
                    long cacheTtl = isEmpty(value) ? emptyTtlSeconds : ttlSeconds;
                    putQuietly(key, value, cacheTtl);
                }
                return value;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("等待菜单缓存重建锁被中断，降级查询数据库: key={}", key);
        } finally {
            if (locked && entry.lock.isHeldByCurrentThread()) {
                entry.lock.unlock();
            }
            releaseLockEntry(key, entry);
        }

        // 没拿到锁：短暂等待持锁线程回填缓存；仍然没有则降级查数据库，避免无限等待。
        for (int i = 0; i < LOCK_RETRY_TIMES; i++) {
            if (!sleepQuietly(LOCK_RETRY_SLEEP_MILLIS)) {
                break;
            }
            cached = getQuietly(key);
            if (cached != null) {
                return cached;
            }
        }
        log.debug("缓存重建锁等待超时，降级查询数据库: key={}", key);
        return loader.get();
    }

    /**
     * 事务提交后删除缓存；没有事务时立即删除。
     *
     * <p>数据库事务回滚时不会执行 afterCommit，因此不会误删缓存。
     * 删除失败只记录日志并重试，最终由 TTL 兜底，不影响已经提交的业务。</p>
     *
     * @param keys 需要删除的缓存 key，允许重复或 null
     */
    public void evictAfterCommit(String... keys) {
        if (keys == null || keys.length == 0) {
            return;
        }
        String[] distinctKeys = Arrays.stream(keys)
                .filter(Objects::nonNull)
                .distinct()
                .toArray(String[]::new);
        if (distinctKeys.length == 0) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evictWithRetry(distinctKeys);
                }
            });
        } else {
            evictWithRetry(distinctKeys);
        }
    }

    /**
     * 删除一组缓存 key；失败重试，且不向调用方抛异常。
     * 该方法运行在事务提交后，不能因为缓存删除失败影响已提交的业务。
     *
     * @param keys 已去重的缓存 key
     */
    private void evictWithRetry(String[] keys) {
        if (!isRedisAvailable()) {
            log.warn("Redis 暂不可用，跳过菜单缓存删除，等待 TTL 过期: keys={}", Arrays.toString(keys));
            return;
        }

        for (int attempt = 1; attempt <= EVICT_ATTEMPTS; attempt++) {
            try {
                for (String key : keys) {
                    redisTemplate.delete(key);
                }
                markRedisAvailable();
                return;
            } catch (RuntimeException e) {
                if (attempt == EVICT_ATTEMPTS) {
                    markRedisUnavailable("删除", Arrays.toString(keys), e);
                    log.error("菜单缓存删除失败，等待 TTL 过期: keys={}", Arrays.toString(keys), e);
                    return;
                }
                if (!sleepQuietly(EVICT_RETRY_SLEEP_MILLIS)) {
                    log.error("菜单缓存删除重试被中断: keys={}", Arrays.toString(keys));
                    return;
                }
            }
        }
    }

    /**
     * 安静地读取缓存：Redis 异常时记录日志并返回 null，让调用方回源数据库。
     *
     * @param key 缓存 key
     * @param <T> 值类型
     * @return 缓存值；未命中或 Redis 异常时返回 null
     */
    @SuppressWarnings("unchecked")
    private <T> T getQuietly(String key) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            markRedisAvailable();
            return (T) value;
        } catch (RuntimeException e) {
            markRedisUnavailable("读取", key, e);
            return null;
        }
    }

    /**
     * 安静地回填缓存：Redis 异常只记录日志，不影响本次查询结果。
     *
     * @param key        缓存 key
     * @param value      非空缓存值
     * @param ttlSeconds 过期秒数，至少 1 秒
     */
    private void putQuietly(String key, Object value, long ttlSeconds) {
        try {
            redisTemplate.opsForValue().set(key, value, Math.max(1L, ttlSeconds), TimeUnit.SECONDS);
            markRedisAvailable();
        } catch (RuntimeException e) {
            markRedisUnavailable("写入", key, e);
        }
    }

    /**
     * 原子获取或创建 key 对应的锁条目，并增加引用计数。
     * 引用计数在释放锁时递减，归零后由 {@link #releaseLockEntry(String, LockEntry)} 移除。
     *
     * @param key 缓存 key
     * @return 该 key 的锁条目
     */
    private LockEntry acquireLockEntry(String key) {
        return localLocks.compute(key, (k, existing) -> {
            LockEntry entry = existing != null ? existing : new LockEntry();
            entry.users.incrementAndGet();
            return entry;
        });
    }

    /**
     * 释放锁条目并递减引用计数。
     * 只有 map 中仍是同一个 entry 时才递减，避免并发删除后误伤新创建的锁。
     *
     * @param key   缓存 key
     * @param entry 本次使用的锁条目
     */
    private void releaseLockEntry(String key, LockEntry entry) {
        localLocks.computeIfPresent(key, (k, current) -> {
            if (current != entry) {
                return current;
            }
            return entry.users.decrementAndGet() == 0 ? null : current;
        });
    }

    /**
     * 判断 Redis 是否已过熔断窗口。
     * 窗口内直接查数据库，避免每个请求都等待 Redis 超时。
     *
     * @return true 表示可以尝试访问 Redis
     */
    private boolean isRedisAvailable() {
        return System.currentTimeMillis() >= redisUnavailableUntil.get();
    }

    /**
     * 标记 Redis 已恢复；从熔断状态恢复时只打印一条日志。
     */
    private void markRedisAvailable() {
        if (redisUnavailableUntil.getAndSet(0L) > 0L) {
            log.info("Redis 菜单缓存恢复可用");
        }
    }

    /**
     * 标记 Redis 短暂不可用，开启 5 秒熔断窗口。
     * 同一窗口内只打印一次 WARN，避免高并发时日志被刷满。
     *
     * @param operation 发生异常的操作，如“读取”“写入”“删除”
     * @param key       相关 key 或 key 列表
     * @param e         Redis 异常
     */
    private void markRedisUnavailable(String operation, String key, RuntimeException e) {
        long now = System.currentTimeMillis();
        long previous = redisUnavailableUntil.getAndSet(now + REDIS_BACKOFF_MILLIS);
        if (previous <= now) {
            log.warn("Redis 菜单缓存{}失败，{}ms 内降级数据库: key={}",
                    operation, REDIS_BACKOFF_MILLIS, key, e);
        } else {
            log.debug("Redis 菜单缓存仍不可用，跳过{}: key={}", operation, key);
        }
    }

    /**
     * 判断回源结果是否为空集合，用于选择短 TTL。
     *
     * @param value 数据库回源结果
     * @return true 表示空集合
     */
    private boolean isEmpty(Object value) {
        return value instanceof Collection && ((Collection<?>) value).isEmpty();
    }

    /**
     * 可中断的休眠；被中断时恢复中断标记并返回 false。
     *
     * @param millis 休眠毫秒数
     * @return true 表示正常休眠结束，false 表示被中断
     */
    private boolean sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * 单个缓存 key 的锁条目。
     * 锁本身只保护“缓存未命中后的数据库回源”，不参与数据库写事务。
     */
    private static final class LockEntry {
        /** 同一 key 的本地互斥锁，保证单 JVM 内只有一个线程重建缓存。 */
        private final ReentrantLock lock = new ReentrantLock();
        /** 当前持有或等待该锁的线程数；归零后可安全从 localLocks 移除。 */
        private final AtomicInteger users = new AtomicInteger();
    }
}
