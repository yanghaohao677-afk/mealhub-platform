package com.mealhub.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.CouponDTO;
import com.mealhub.dto.CouponPageQueryDTO;
import com.mealhub.entity.Coupon;
import com.mealhub.entity.UserCoupon;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.UserCouponMapper;
import com.mealhub.result.PageResult;
import com.mealhub.service.CouponService;
import com.mealhub.vo.CouponDiscountVO;
import com.mealhub.vo.UserCouponVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 普通优惠券服务。
 *
 * <p>库存使用 MySQL 条件更新扣减；用户领取唯一性由
 * user_coupon(user_id, coupon_id) 唯一索引兜底。订单使用时再用条件更新占用，
 * 避免同一张券被两个订单同时使用。</p>
 */
@Service
@Slf4j
public class CouponServiceImpl implements CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    public CouponServiceImpl(CouponMapper couponMapper, UserCouponMapper userCouponMapper) {
        this.couponMapper = couponMapper;
        this.userCouponMapper = userCouponMapper;
    }

    /**
     * 创建优惠券。
     */
    @Override
    public void create(CouponDTO couponDTO) {
        // 验证优惠券字段
        validateCouponFields(couponDTO);
        LocalDateTime now = LocalDateTime.now();
        Long userId = BaseContext.getCurrentId();

        // 创建优惠券
        Coupon coupon = new Coupon();
        BeanUtils.copyProperties(couponDTO, coupon);
        coupon.setId(null);
        coupon.setTotalCount(couponDTO.getTotalCount() == null ? 0 : couponDTO.getTotalCount());
        coupon.setClaimedCount(0);
        coupon.setStatus(Coupon.OFF);
        coupon.setIsSeckill(0);
        coupon.setCreateTime(now);
        coupon.setUpdateTime(now);
        coupon.setCreateUser(userId);
        coupon.setUpdateUser(userId);
        couponMapper.insert(coupon);
    }

    /**
     * 更新优惠券信息。
     */
    @Override
    public void update(CouponDTO couponDTO) {
        if (couponDTO == null || couponDTO.getId() == null) {
            throw new BaseException(MessageConstant.COUPON_INVALID);
        }
        Coupon existing = couponMapper.getById(couponDTO.getId());
        if (existing == null) {
            throw new BaseException(MessageConstant.COUPON_NOT_FOUND);
        }
        validateCouponFields(couponDTO);
        if (couponDTO.getTotalCount() != null
                && couponDTO.getTotalCount() > 0
                && couponDTO.getTotalCount() < existing.getClaimedCount()) {
            throw new BaseException("发放总量不能小于已领取数量");
        }

        Coupon coupon = new Coupon();
        BeanUtils.copyProperties(couponDTO, coupon);
        coupon.setUpdateTime(LocalDateTime.now());
        coupon.setUpdateUser(BaseContext.getCurrentId());
        couponMapper.update(coupon);
    }

    /**
     * 分页查询优惠券列表。
     */
    @Override
    public PageResult pageQuery(CouponPageQueryDTO query) {
        int page = query.getPage() == null ? 1 : query.getPage();
        int pageSize = query.getPageSize() == null ? 10 : query.getPageSize();
        PageHelper.startPage(page, pageSize);
        Page<Coupon> result = couponMapper.pageQuery(query);
        return new PageResult(result.getTotal(), result.getResult());
    }

    /**
     * 根据ID获取优惠券详情。
     */
    @Override
    public Coupon getById(Long id) {
        Coupon coupon = couponMapper.getById(id);
        if (coupon == null) {
            throw new BaseException(MessageConstant.COUPON_NOT_FOUND);
        }
        return coupon;
    }

    /**
     * 更新优惠券状态。
     */
    @Override
    public void updateStatus(Integer status, Long id) {
        if (!Coupon.ON.equals(status) && !Coupon.OFF.equals(status)) {
            throw new BaseException(MessageConstant.COUPON_STATUS_INVALID);
        }
        Coupon coupon = couponMapper.getById(id);
        if (coupon == null) {
            throw new BaseException(MessageConstant.COUPON_NOT_FOUND);
        }
        if (Coupon.ON.equals(status)) {
            LocalDateTime now = LocalDateTime.now();
            if (coupon.getClaimEndTime() == null || !coupon.getClaimEndTime().isAfter(now)
                    || coupon.getUseEndTime() == null || !coupon.getUseEndTime().isAfter(now)) {
                throw new BaseException(MessageConstant.COUPON_TIME_INVALID);
            }
        }
        couponMapper.updateStatus(id, status, BaseContext.getCurrentId());
    }

    /**
     * 列出当前用户可用的优惠券。
     */
    @Override
    public List<Coupon> listAvailable() {
        Long userId = currentUserId();
        return couponMapper.listAvailable(userId, LocalDateTime.now());
    }

    /**
     * 用户领取优惠券。
     */
    @Override
    @Transactional
    public void claim(Long couponId) {
        Long userId = currentUserId();
        LocalDateTime now = LocalDateTime.now();
        Coupon coupon = couponMapper.getById(couponId);
        if (coupon == null || !Coupon.ON.equals(coupon.getStatus())
                || Integer.valueOf(1).equals(coupon.getIsSeckill())) {
            throw new BaseException(MessageConstant.COUPON_NOT_AVAILABLE);
        }
        if (now.isBefore(coupon.getClaimStartTime()) || now.isAfter(coupon.getClaimEndTime())) {
            throw new BaseException(MessageConstant.COUPON_NOT_AVAILABLE);
        }
        if (!coupon.getUseEndTime().isAfter(now)) {
            throw new BaseException(MessageConstant.COUPON_EXPIRED);
        }

        // 减库存
        int affected = couponMapper.claimStock(couponId, now);
        if (affected == 0) {
            throw new BaseException(MessageConstant.COUPON_NOT_AVAILABLE);
        }

        UserCoupon userCoupon = UserCoupon.builder()
                .userId(userId)
                .couponId(couponId)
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
            // 唯一索引兜底并发重复领取；事务回滚上面已经增加的库存
            throw new BaseException(MessageConstant.COUPON_ALREADY_CLAIMED);
        }
    }

    /**
     * 列出当前用户领取的优惠券。
     */
    @Override
    public List<UserCouponVO> listMy(Integer status) {
        if (status != null && !UserCoupon.UNUSED.equals(status)
                && !UserCoupon.USED.equals(status) && !UserCoupon.EXPIRED.equals(status)) {
            throw new BaseException(MessageConstant.COUPON_STATUS_INVALID);
        }
        return userCouponMapper.listMy(currentUserId(), status, LocalDateTime.now());
    }

    /**
     * 验证优惠券是否可用。
     */
    @Override
    public CouponDiscountVO validateForOrder(Long userId, Long userCouponId, BigDecimal originalAmount) {
        // 如果用户优惠券ID为空，则返回原价
        if (userCouponId == null) {
            return new CouponDiscountVO(null, originalAmount, BigDecimal.ZERO);
        }
        // 验证订单金额
        if (originalAmount == null || originalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BaseException(MessageConstant.COUPON_INVALID);
        }

        // 验证用户优惠券
        UserCoupon userCoupon = userCouponMapper.getByIdAndUser(userCouponId, userId);
        if (userCoupon == null) {
            throw new BaseException(MessageConstant.COUPON_NOT_OWNED);
        }
        if (UserCoupon.USED.equals(userCoupon.getStatus()) || userCoupon.getOrderId() != null) {
            // 优惠券已使用或已订单
            throw new BaseException(MessageConstant.COUPON_ALREADY_USED);
        }
        // 验证优惠券状态和有效期
        LocalDateTime now = LocalDateTime.now();
        if (UserCoupon.EXPIRED.equals(userCoupon.getStatus())
                || !userCoupon.getExpireTime().isAfter(now)) {
            throw new BaseException(MessageConstant.COUPON_EXPIRED);
        }
        if (now.isBefore(userCoupon.getUseStartTime())) {
            // 优惠券未到使用时间
            throw new BaseException(MessageConstant.COUPON_NOT_STARTED);
        }
        if (originalAmount.compareTo(userCoupon.getMinAmount()) < 0) {
            // 订单金额未达到优惠券使用门槛
            throw new BaseException(MessageConstant.COUPON_THRESHOLD_NOT_MET);
        }

        // 计算优惠金额
        BigDecimal discount = userCoupon.getDiscountAmount().min(originalAmount)
                .setScale(2, RoundingMode.HALF_UP);
        if (discount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BaseException(MessageConstant.COUPON_INVALID);
        }
        return new CouponDiscountVO(userCouponId, originalAmount, discount);
    }

    /**
     * 使用优惠券。
     */
    @Override
    public void useForOrder(Long userId, Long userCouponId, Long orderId) {
        if (userCouponId == null) {
            return;
        }
        int affected = userCouponMapper.useCoupon(userCouponId, userId, orderId, LocalDateTime.now());
        if (affected == 0) {
            throw new BaseException(MessageConstant.COUPON_ALREADY_USED);
        }
    }

    /**
     * 恢复优惠券。
     */
    @Override
    public void restoreByOrderId(Long orderId) {
        if (orderId == null) {
            return;
        }
        int restored = userCouponMapper.restoreByOrderId(orderId, LocalDateTime.now());
        if (restored > 0) {
            log.info("订单取消/拒单，已恢复优惠券，orderId={}", orderId);
        }
    }

    /**
     * 获取当前用户ID。
     */
    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BaseException(MessageConstant.USER_NOT_LOGIN);
        }
        return userId;
    }

    /**
     * 验证优惠券字段。
     */
    private void validateCouponFields(CouponDTO dto) {
        if (dto == null || dto.getName() == null || dto.getName().trim().isEmpty()
                || dto.getDiscountAmount() == null
                || dto.getDiscountAmount().compareTo(BigDecimal.ZERO) <= 0
                || dto.getMinAmount() == null
                || dto.getMinAmount().compareTo(BigDecimal.ZERO) < 0
                || dto.getTotalCount() != null && dto.getTotalCount() < 0
                || dto.getClaimStartTime() == null || dto.getClaimEndTime() == null
                || dto.getUseStartTime() == null || dto.getUseEndTime() == null
                || !dto.getClaimEndTime().isAfter(dto.getClaimStartTime())
                || !dto.getUseEndTime().isAfter(dto.getUseStartTime())) {
            throw new BaseException(MessageConstant.COUPON_INVALID);
        }
    }
}
