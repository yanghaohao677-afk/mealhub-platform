package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.entity.Coupon;
import com.mealhub.entity.UserCoupon;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.UserCouponMapper;
import com.mealhub.vo.CouponDiscountVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 普通优惠券服务单元测试，不依赖真实 MySQL。
 */
class CouponServiceImplTest {

    private CouponMapper couponMapper;
    private UserCouponMapper userCouponMapper;
    private CouponServiceImpl couponService;

    @BeforeEach
    void setUp() {
        couponMapper = mock(CouponMapper.class);
        userCouponMapper = mock(UserCouponMapper.class);
        couponService = new CouponServiceImpl(couponMapper, userCouponMapper);
        BaseContext.setCurrentId(7L);
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    @Test
    void validatesOwnedCouponAndCalculatesDiscount() {
        UserCoupon uc = usableCoupon();
        when(userCouponMapper.getByIdAndUser(11L, 7L)).thenReturn(uc);

        CouponDiscountVO result = couponService.validateForOrder(7L, 11L, new BigDecimal("100.00"));

        assertEquals(new BigDecimal("10.00"), result.getDiscountAmount());
        assertEquals(new BigDecimal("100.00"), result.getOriginalAmount());
    }

    @Test
    void rejectsCouponBelowThreshold() {
        UserCoupon uc = usableCoupon();
        when(userCouponMapper.getByIdAndUser(11L, 7L)).thenReturn(uc);

        BaseException ex = assertThrows(BaseException.class,
                () -> couponService.validateForOrder(7L, 11L, new BigDecimal("49.99")));
        assertEquals(MessageConstant.COUPON_THRESHOLD_NOT_MET, ex.getMessage());
    }

    @Test
    void rejectsExpiredCoupon() {
        UserCoupon uc = usableCoupon();
        uc.setExpireTime(LocalDateTime.now().minusSeconds(1));
        when(userCouponMapper.getByIdAndUser(11L, 7L)).thenReturn(uc);

        BaseException ex = assertThrows(BaseException.class,
                () -> couponService.validateForOrder(7L, 11L, new BigDecimal("100.00")));
        assertEquals(MessageConstant.COUPON_EXPIRED, ex.getMessage());
    }

    @Test
    void rejectsUsedCoupon() {
        UserCoupon uc = usableCoupon();
        uc.setStatus(UserCoupon.USED);
        when(userCouponMapper.getByIdAndUser(11L, 7L)).thenReturn(uc);

        BaseException ex = assertThrows(BaseException.class,
                () -> couponService.validateForOrder(7L, 11L, new BigDecimal("100.00")));
        assertEquals(MessageConstant.COUPON_ALREADY_USED, ex.getMessage());
    }

    @Test
    void rejectsCouponOwnedByAnotherUser() {
        when(userCouponMapper.getByIdAndUser(11L, 7L)).thenReturn(null);

        BaseException ex = assertThrows(BaseException.class,
                () -> couponService.validateForOrder(7L, 11L, new BigDecimal("100.00")));
        assertEquals(MessageConstant.COUPON_NOT_OWNED, ex.getMessage());
    }

    @Test
    void duplicateClaimIsReportedAndStockChangeRolledBackByTransaction() {
        Coupon coupon = usableCouponTemplate();
        when(couponMapper.getById(1L)).thenReturn(coupon);
        when(couponMapper.claimStock(anyLong(), any())).thenReturn(1);
        doThrow(new DuplicateKeyException("duplicate user_coupon"))
                .when(userCouponMapper).insert(any(UserCoupon.class));

        BaseException ex = assertThrows(BaseException.class, () -> couponService.claim(1L));
        assertEquals(MessageConstant.COUPON_ALREADY_CLAIMED, ex.getMessage());
        verify(couponMapper).claimStock(anyLong(), any());
    }

    private UserCoupon usableCoupon() {
        return UserCoupon.builder()
                .id(11L)
                .userId(7L)
                .couponId(1L)
                .couponName("满100减10")
                .discountAmount(new BigDecimal("10.00"))
                .minAmount(new BigDecimal("50.00"))
                .useStartTime(LocalDateTime.now().minusHours(1))
                .expireTime(LocalDateTime.now().plusDays(1))
                .receiveTime(LocalDateTime.now().minusDays(1))
                .status(UserCoupon.UNUSED)
                .build();
    }

    private Coupon usableCouponTemplate() {
        return Coupon.builder()
                .id(1L)
                .name("满100减10")
                .discountAmount(new BigDecimal("10.00"))
                .minAmount(new BigDecimal("50.00"))
                .totalCount(100)
                .claimedCount(0)
                .claimStartTime(LocalDateTime.now().minusHours(1))
                .claimEndTime(LocalDateTime.now().plusDays(1))
                .useStartTime(LocalDateTime.now().minusHours(1))
                .useEndTime(LocalDateTime.now().plusDays(1))
                .status(Coupon.ON)
                .build();
    }
}
