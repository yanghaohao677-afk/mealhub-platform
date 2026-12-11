package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.SeckillActivityDTO;
import com.mealhub.dto.SeckillPageQueryDTO;
import com.mealhub.entity.Coupon;
import com.mealhub.entity.SeckillActivity;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.SeckillActivityMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.SeckillService;
import com.mealhub.vo.SeckillActivityVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀优惠券服务。
 *
 * <p>库存扣减顺序：Redis Lua 原子预扣（库存 + 用户占位），成功后 MySQL 条件扣减
 * 并插入 user_coupon。MySQL 失败时补偿 Redis。MySQL 是最终库存事实源，
 * Redis 丢失后可由 available_stock 重新预热，B 端提供 syncStock 修复入口。</p>
 */
@Service
@Slf4j
public class SeckillServiceImpl implements SeckillService {

    private static final String STOCK_KEY_PREFIX = "mealhub:seckill:stock:";
    private static final String USER_KEY_PREFIX = "mealhub:seckill:user:";
    private static final long STOCK_TTL_BUFFER_SECONDS = 3600;

    /**
     * 返回 1 成功，-1 库存不足，-2 用户重复参与，-3 库存未预热。
     */
    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setResultType(Long.class);
        SECKILL_SCRIPT.setScriptText(
                "local stock = redis.call('GET', KEYS[1])\n" +
                        "if not stock then return -3 end\n" +
                        "if tonumber(stock) <= 0 then return -1 end\n" +
                        "if redis.call('EXISTS', KEYS[2]) == 1 then return -2 end\n" +
                        "redis.call('DECR', KEYS[1])\n" +
                        "redis.call('SET', KEYS[2], '1', 'EX', ARGV[1])\n" +
                        "return 1\n"
        );
    }

    private final SeckillActivityMapper activityMapper;
    private final CouponMapper couponMapper;
    private final SeckillClaimService claimService;
    private final StringRedisTemplate stringRedisTemplate;

    public SeckillServiceImpl(SeckillActivityMapper activityMapper,
                              CouponMapper couponMapper,
                              SeckillClaimService claimService,
                              StringRedisTemplate stringRedisTemplate) {
        this.activityMapper = activityMapper;
        this.couponMapper = couponMapper;
        this.claimService = claimService;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 创建秒杀活动。
     */
    @Override
    @Transactional
    public void create(SeckillActivityDTO dto) {
        // 参数校验
        if (dto == null || dto.getCouponId() == null) {
            throw new BaseException(MessageConstant.SECKILL_COUPON_INVALID);
        }
        // 校验秒杀活动时间库存参数
        validateTimesAndStock(dto.getStartTime(), dto.getEndTime(), dto.getStock());

        Coupon coupon = couponMapper.getById(dto.getCouponId());
        // 校验优惠券是否适用于秒杀
        validateCouponForSeckill(coupon, dto);

        if (activityMapper.getByCouponId(dto.getCouponId()) != null) {
            throw new BaseException("该优惠券已创建秒杀活动");
        }

        LocalDateTime now = LocalDateTime.now();
        Long userId = BaseContext.getCurrentId();
        SeckillActivity activity = SeckillActivity.builder()
                .couponId(dto.getCouponId())
                .startTime(dto.getStartTime())
                .endTime(dto.getEndTime())
                .totalStock(dto.getStock())
                .availableStock(dto.getStock())
                .status(SeckillActivity.DRAFT)
                .createTime(now)
                .updateTime(now)
                .createUser(userId)
                .updateUser(userId)
                .build();
        activityMapper.insert(activity);
        // 标记为秒杀券，普通领取接口从此拒绝该券
        couponMapper.markSeckill(dto.getCouponId());
    }

    /**
     * 更新秒杀活动。
     */
    @Override
    @Transactional
    public void update(SeckillActivityDTO dto) {
        // 参数校验
        if (dto == null || dto.getId() == null) {
            throw new BaseException(MessageConstant.SECKILL_NOT_FOUND);
        }
        // 校验秒杀活动是否存在
        SeckillActivity existing = activityMapper.getById(dto.getId());
        if (existing == null) {
            throw new BaseException(MessageConstant.SECKILL_NOT_FOUND);
        }
        // 校验秒杀活动是否已经开始
        if (!LocalDateTime.now().isBefore(existing.getStartTime())) {
            throw new BaseException("秒杀开始后不能修改活动或库存");
        }
        // 校验秒杀活动时间库存参数
        validateTimesAndStock(dto.getStartTime(), dto.getEndTime(), dto.getStock());
        // 校验优惠券是否适用于秒杀
        Coupon coupon = couponMapper.getById(existing.getCouponId());
        validateCouponForSeckill(coupon, dto);

        SeckillActivity update = SeckillActivity.builder()
                .id(dto.getId())
                .startTime(dto.getStartTime())
                .endTime(dto.getEndTime())
                .totalStock(dto.getStock())
                .availableStock(dto.getStock())
                .updateTime(LocalDateTime.now())
                .updateUser(BaseContext.getCurrentId())
                .build();
        activityMapper.update(update);
        if (SeckillActivity.ONLINE.equals(existing.getStatus())) {
            // 活动尚未开始，允许调整库存；重置 Redis 为最新库存
            SeckillActivity latest = activityMapper.getById(dto.getId());
            preheat(latest);
        }
    }

    /**
     * 分页查询秒杀活动。
     */
    @Override
    public PageResult pageQuery(SeckillPageQueryDTO query) {
        int page = query.getPage() == null ? 1 : query.getPage();
        int pageSize = query.getPageSize() == null ? 10 : query.getPageSize();
        PageHelper.startPage(page, pageSize);
        Page<SeckillActivityVO> result = activityMapper.pageQuery(query);
        return new PageResult(result.getTotal(), result.getResult());
    }

    /**
     * 根据 id 获取秒杀活动。
     */
    @Override
    public SeckillActivityVO getById(Long id) {
        SeckillActivityVO vo = activityMapper.getVOById(id);
        if (vo == null) {
            throw new BaseException(MessageConstant.SECKILL_NOT_FOUND);
        }
        return vo;
    }

    /**
     * 更新秒杀活动状态。
     */
    @Override
    @Transactional
    public void updateStatus(Integer status, Long id) {
        // 参数校验
        if (!SeckillActivity.ONLINE.equals(status) && !SeckillActivity.DRAFT.equals(status)) {
            throw new BaseException(MessageConstant.COUPON_STATUS_INVALID);
        }
        // 校验秒杀活动是否存在
        SeckillActivity activity = activityMapper.getById(id);
        if (activity == null) {
            throw new BaseException(MessageConstant.SECKILL_NOT_FOUND);
        }
        // 校验秒杀活动状态是否允许更新
        if (SeckillActivity.ONLINE.equals(status)) {
            LocalDateTime now = LocalDateTime.now();
            if (!activity.getEndTime().isAfter(now) || activity.getAvailableStock() <= 0) {
                throw new BaseException(MessageConstant.SECKILL_NOT_AVAILABLE);
            }
        }
        activityMapper.updateStatus(id, status, BaseContext.getCurrentId());

        if (SeckillActivity.ONLINE.equals(status)) {
            SeckillActivity latest = activityMapper.getById(id);
            // 上架必须完成预热；失败则事务回滚，避免活动显示在线但 Redis 无库存
            preheat(latest);
        } else {
            try {
                stringRedisTemplate.delete(stockKey(id));
            } catch (RuntimeException e) {
                log.warn("秒杀下架后清理 Redis 库存失败，activityId={}", id, e);
            }
        }
    }

    /**
     * 同步秒杀活动库存到 Redis。
     */
    @Override
    public void syncStock(Long id) {
        SeckillActivity activity = activityMapper.getById(id);
        if (activity == null) {
            throw new BaseException(MessageConstant.SECKILL_NOT_FOUND);
        }
        try {
            stringRedisTemplate.opsForValue().set(
                    stockKey(id),
                    String.valueOf(Math.max(0, activity.getAvailableStock())),
                    stockTtl(activity.getEndTime()),
                    TimeUnit.SECONDS
            );
        } catch (RuntimeException e) {
            log.error("同步秒杀 Redis 库存失败，activityId={}", id, e);
            throw new BaseException(MessageConstant.SECKILL_REDIS_UNAVAILABLE);
        }
    }

    /**
     * 列出所有可参与的秒杀活动。
     */
    @Override
    public List<SeckillActivityVO> listActive() {
        return activityMapper.listActive(LocalDateTime.now());
    }

    /**
     * 参与秒杀活动。
     */
    @Override
    public void participate(Long activityId) {
        Long userId = currentUserId();
        LocalDateTime now = LocalDateTime.now();
        SeckillActivity activity = activityMapper.getById(activityId);
        if (activity == null || !SeckillActivity.ONLINE.equals(activity.getStatus())
                || now.isBefore(activity.getStartTime()) || !now.isBefore(activity.getEndTime())) {
            throw new BaseException(MessageConstant.SECKILL_NOT_AVAILABLE);
        }

        String stockKey = stockKey(activityId);
        String userKey = userKey(activityId, userId);
        long ttl = stockTtl(activity.getEndTime());
        Long result;
        try {
            ensurePreheat(activity);
            result = stringRedisTemplate.execute(
                    SECKILL_SCRIPT,
                    java.util.Arrays.asList(stockKey, userKey),
                    String.valueOf(ttl)
            );
        } catch (BaseException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("秒杀 Redis 预扣失败，activityId={}", activityId, e);
            throw new BaseException(MessageConstant.SECKILL_REDIS_UNAVAILABLE);
        }

        if (Long.valueOf(-1L).equals(result)) {
            throw new BaseException(MessageConstant.SECKILL_SOLD_OUT);
        }
        if (Long.valueOf(-2L).equals(result)) {
            throw new BaseException(MessageConstant.SECKILL_DUPLICATE);
        }
        if (!Long.valueOf(1L).equals(result)) {
            throw new BaseException(MessageConstant.SECKILL_REDIS_UNAVAILABLE);
        }

        try {
            claimService.claim(activityId, userId);
        } catch (RuntimeException e) {
            rollbackRedis(activityId, stockKey, userKey);
            throw e;
        }
    }

    /**
     * 确保秒杀活动库存预热。
     */
    private void ensurePreheat(SeckillActivity activity) {
        String key = stockKey(activity.getId());
        try {
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return;
            }
            stringRedisTemplate.opsForValue().setIfAbsent(
                    key,
                    String.valueOf(Math.max(0, activity.getAvailableStock())),
                    stockTtl(activity.getEndTime()),
                    TimeUnit.SECONDS
            );
        } catch (RuntimeException e) {
            log.error("秒杀库存预热失败，activityId={}", activity.getId(), e);
            throw new BaseException(MessageConstant.SECKILL_REDIS_UNAVAILABLE);
        }
    }

    /**
     * 预热秒杀活动库存到 Redis。
     */
    private void preheat(SeckillActivity activity) {
        try {
            stringRedisTemplate.opsForValue().set(
                    stockKey(activity.getId()),
                    String.valueOf(Math.max(0, activity.getAvailableStock())),
                    stockTtl(activity.getEndTime()),
                    TimeUnit.SECONDS
            );
        } catch (RuntimeException e) {
            log.error("秒杀库存预热失败，activityId={}", activity.getId(), e);
            throw new BaseException(MessageConstant.SECKILL_REDIS_UNAVAILABLE);
        }
    }

    /**
     * 回滚 Redis 库存。
     */
    private void rollbackRedis(Long activityId, String stockKey, String userKey) {
        try {
            // 以最新活动库存为事实源
            SeckillActivity latest = activityMapper.getById(activityId);
            if (latest != null) {
                // 以 MySQL 剩余库存为事实源；能同时修复重复参与和数据库售罄两种情况
                stringRedisTemplate.opsForValue().set(
                        stockKey,
                        String.valueOf(Math.max(0, latest.getAvailableStock())),
                        stockTtl(latest.getEndTime()),
                        TimeUnit.SECONDS
                );
            } else {
                stringRedisTemplate.opsForValue().increment(stockKey);
            }
            stringRedisTemplate.delete(userKey);
        } catch (RuntimeException e) {
            // 补偿失败时 Redis 库存可能偏多/偏少，但 MySQL 条件扣减仍能防止超卖；由 syncStock 修复
            log.error("秒杀 Redis 补偿失败，stockKey={}, userKey={}", stockKey, userKey, e);
        }
    }

    /**
     * 计算秒杀库存有效期。
     */
    private long stockTtl(LocalDateTime endTime) {
        long seconds = Duration.between(LocalDateTime.now(), endTime).getSeconds()
                + STOCK_TTL_BUFFER_SECONDS;
        return Math.max(seconds, 60L);
    }

    /**
     * 获取秒杀库存 Redis 键。
     */
    private String stockKey(Long activityId) {
        return STOCK_KEY_PREFIX + activityId;
    }

    /**
     * 获取秒杀用户 Redis 键。
     */
    private String userKey(Long activityId, Long userId) {
        return USER_KEY_PREFIX + activityId + ":" + userId;
    }

    /**
     * 获取当前用户 ID。
     */
    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BaseException(MessageConstant.USER_NOT_LOGIN);
        }
        return userId;
    }

    /**
     * 校验秒杀活动时间库存参数
     */
    private void validateTimesAndStock(LocalDateTime startTime, LocalDateTime endTime, Integer stock) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)
                || stock == null || stock <= 0) {
            throw new BaseException(MessageConstant.SECKILL_STOCK_INVALID);
        }
    }

    /**
     * 校验优惠券是否适用于秒杀
     */
    private void validateCouponForSeckill(Coupon coupon, SeckillActivityDTO dto) {
        if (coupon == null || coupon.getUseStartTime() == null || coupon.getUseEndTime() == null
                || coupon.getDiscountAmount() == null || coupon.getMinAmount() == null
                || !coupon.getUseStartTime().isBefore(dto.getEndTime())
                || coupon.getUseEndTime().isBefore(dto.getEndTime())) {
            throw new BaseException(MessageConstant.SECKILL_COUPON_INVALID);
        }
    }
}
