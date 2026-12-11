package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.entity.Coupon;
import com.mealhub.entity.SeckillActivity;
import com.mealhub.entity.UserCoupon;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.SeckillActivityMapper;
import com.mealhub.mapper.UserCouponMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 秒杀成功后的 MySQL 落库边界。
 *
 * <p>Redis Lua 只负责预扣；本方法在事务内再次条件扣减 available_stock 并插入
 * user_coupon。任一步失败都会回滚，由调用方补偿 Redis 库存。</p>
 */
@Service
public class SeckillClaimService {

    private final SeckillActivityMapper activityMapper;
    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    public SeckillClaimService(SeckillActivityMapper activityMapper,
                               CouponMapper couponMapper,
                               UserCouponMapper userCouponMapper) {
        this.activityMapper = activityMapper;
        this.couponMapper = couponMapper;
        this.userCouponMapper = userCouponMapper;
    }

    @Transactional
    public void claim(Long activityId, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        // 校验秒杀活动
        SeckillActivity activity = activityMapper.getById(activityId);
        if (activity == null || !SeckillActivity.ONLINE.equals(activity.getStatus())
                || now.isBefore(activity.getStartTime()) || !now.isBefore(activity.getEndTime())) {
            throw new BaseException(MessageConstant.SECKILL_NOT_AVAILABLE);
        }

        // 校验优惠券
        Coupon coupon = couponMapper.getById(activity.getCouponId());
        if (coupon == null || !Integer.valueOf(1).equals(coupon.getIsSeckill())
                || coupon.getUseEndTime() == null || !coupon.getUseEndTime().isAfter(now)) {
            throw new BaseException(MessageConstant.SECKILL_COUPON_INVALID);
        }

        // 减库存
        int affected = activityMapper.decrementStock(activityId, now);
        if (affected == 0) {
            throw new BaseException(MessageConstant.SECKILL_SOLD_OUT);
        }

        // 生成用户优惠券
        UserCoupon userCoupon = UserCoupon.builder()
                .userId(userId)
                .couponId(coupon.getId())
                .couponName(coupon.getName())
                .discountAmount(coupon.getDiscountAmount())
                .minAmount(coupon.getMinAmount())
                .useStartTime(coupon.getUseStartTime())
                .expireTime(coupon.getUseEndTime())
                .receiveTime(now)
                .status(UserCoupon.UNUSED)
                .build();
        try {
            userCouponMapper.insert(userCoupon);
        } catch (DuplicateKeyException e) {
            throw new BaseException(MessageConstant.SECKILL_DUPLICATE);
        }
    }
}
