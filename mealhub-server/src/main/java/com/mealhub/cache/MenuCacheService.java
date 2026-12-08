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
import java.util.function.Supplier;

/**
 * 菜单缓存的统一访问入口。
 *
 * <p>只服务分类、菜品、套餐、套餐明细四类缓存，不替换现有 RedisTemplate，
 * 也不承担店铺状态、订单超时队列等 Redis 用途。</p>
 */
@Component
@Slf4j
public class MenuCacheService {

    private static final long LOCK_WAIT_MILLIS = 200L;
    private static final long LOCK_RETRY_SLEEP_MILLIS = 30L;
    private static final int LOCK_RETRY_TIMES = 3;
    private static final long REDIS_BACKOFF_MILLIS = 5000L;
    private static final int EVICT_ATTEMPTS = 3;
    private static final long EVICT_RETRY_SLEEP_MILLIS = 30L;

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

    public MenuCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 读缓存；未命中时用同 key 的本地锁保护数据库回源。
     *
     * @param key             缓存 key
     * @param ttlSeconds      非空结果 TTL
     * @param emptyTtlSeconds 空结果 TTL
     * @param loader          数据库回源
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
     * 删除失败只记录日志，由 TTL 兜底，不影响已经提交的业务。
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

    private void putQuietly(String key, Object value, long ttlSeconds) {
        try {
            redisTemplate.opsForValue().set(key, value, Math.max(1L, ttlSeconds), TimeUnit.SECONDS);
            markRedisAvailable();
        } catch (RuntimeException e) {
            markRedisUnavailable("写入", key, e);
        }
    }

    private LockEntry acquireLockEntry(String key) {
        return localLocks.compute(key, (k, existing) -> {
            LockEntry entry = existing != null ? existing : new LockEntry();
            entry.users.incrementAndGet();
            return entry;
        });
    }

    private void releaseLockEntry(String key, LockEntry entry) {
        localLocks.computeIfPresent(key, (k, current) -> {
            if (current != entry) {
                return current;
            }
            return entry.users.decrementAndGet() == 0 ? null : current;
        });
    }

    private boolean isRedisAvailable() {
        return System.currentTimeMillis() >= redisUnavailableUntil.get();
    }

    private void markRedisAvailable() {
        if (redisUnavailableUntil.getAndSet(0L) > 0L) {
            log.info("Redis 菜单缓存恢复可用");
        }
    }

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

    private boolean isEmpty(Object value) {
        return value instanceof Collection && ((Collection<?>) value).isEmpty();
    }

    private boolean sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static final class LockEntry {
        private final java.util.concurrent.locks.ReentrantLock lock = new java.util.concurrent.locks.ReentrantLock();
        private final AtomicInteger users = new AtomicInteger();
    }
}
