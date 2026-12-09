package com.mealhub.cache;

import com.mealhub.constant.MessageConstant;
import com.mealhub.entity.User;
import com.mealhub.exception.UserBlacklistedException;
import com.mealhub.exception.UserNotFoundException;
import com.mealhub.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * C 端用户状态缓存。
 *
 * <p>缓存 key 为 mealhub:user:status:{userId}，缓存正常和拉黑两种状态，TTL 5 分钟。
 * 读缓存失败时回退 MySQL；写缓存失败时加入本地强制回源集合，避免旧缓存继续放行。</p>
 */
@Service
@Slf4j
public class UserStatusCacheService {

    private static final String KEY_PREFIX = "mealhub:user:status:";
    private static final long STATUS_TTL_MINUTES = 5L;

    private final RedisTemplate<String, Object> redisTemplate;
    private final UserMapper userMapper;

    /**
     * Redis 状态更新失败的用户集合。
     * 后续请求对这些用户跳过 Redis，直接查 MySQL，避免旧状态继续生效。
     */
    private final Set<Long> forceDatabaseUsers = ConcurrentHashMap.newKeySet();

    public UserStatusCacheService(RedisTemplate<String, Object> redisTemplate, UserMapper userMapper) {
        this.redisTemplate = redisTemplate;
        this.userMapper = userMapper;
    }

    /**
     * 校验用户状态：正常放行，黑名单或不存在则抛业务异常。
     *
     * @param userId 用户 id
     */
    public void checkStatus(Long userId) {
        Integer status = getStatus(userId);
        if (status == null) {
            throw new UserNotFoundException(MessageConstant.USER_NOT_FOUND);
        }
        if (User.BLACKLISTED.equals(status)) {
            throw new UserBlacklistedException(MessageConstant.USER_BLACKLISTED);
        }
    }

    /**
     * 获取用户状态，优先 Redis，未命中回源 MySQL 并回填。
     *
     * @param userId 用户 id
     * @return 1 正常，0 拉黑；用户不存在返回 null
     */
    public Integer getStatus(Long userId) {
        if (userId == null) {
            return null;
        }

        // 上一次 Redis 更新失败：跳过缓存，直接以 MySQL 为准
        if (!forceDatabaseUsers.contains(userId)) {
            Integer cached = getCachedStatus(userId);
            if (cached != null) {
                return cached;
            }
        }

        User user = userMapper.getById(userId);
        if (user == null) {
            forceDatabaseUsers.remove(userId);
            return null;
        }

        Integer status = user.getStatus() == null ? User.NORMAL : user.getStatus();
        cacheStatus(userId, status);
        return status;
    }

    /**
     * 数据库事务提交后更新 Redis 状态；无事务时立即更新。
     * 更新失败只记录日志并标记强制回源，不影响已提交的数据库业务。
     *
     * @param userId 用户 id
     * @param status 1 正常，0 拉黑
     */
    public void updateAfterCommit(Long userId, Integer status) {
        if (userId == null || status == null) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cacheStatus(userId, status);
                }
            });
        } else {
            // 理论上黑名单/解封都在事务中调用；这里作为兜底
            cacheStatus(userId, status);
        }
    }

    /**
     * 从 Redis 缓存中获取用户状态。
     *
     * @param userId 用户 id
     * @return 1 正常，0 拉黑；用户不存在返回 null
     */
    private Integer getCachedStatus(Long userId) {
        try {
            Object value = redisTemplate.opsForValue().get(cacheKey(userId));
            if (value == null) {
                return null;
            }
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            return Integer.valueOf(value.toString());
        } catch (RuntimeException e) {
            // Redis 不可用时跳过缓存，后续请求直接查 MySQL，避免反复等待 Redis 超时
            forceDatabaseUsers.add(userId);
            log.warn("读取用户状态缓存失败，回退 MySQL: userId={}", userId, e);
            return null;
        }
    }

    /**
     * 更新用户状态缓存。
     *
     * @param userId 用户 id
     * @param status 1 正常，0 拉黑
     */
    private void cacheStatus(Long userId, Integer status) {
        try {
            redisTemplate.opsForValue().set(
                    cacheKey(userId),
                    status,
                    STATUS_TTL_MINUTES,
                    TimeUnit.MINUTES
            );
            forceDatabaseUsers.remove(userId);
        } catch (RuntimeException e) {
            // 旧缓存可能仍然是正常状态，必须让后续请求绕过缓存直接查库
            forceDatabaseUsers.add(userId);
            log.error("更新用户状态缓存失败，后续请求将回退 MySQL: userId={}, status={}", userId, status, e);
        }
    }

    private String cacheKey(Long userId) {
        return KEY_PREFIX + userId;
    }
}
