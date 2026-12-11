package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.entity.Coupon;
import com.mealhub.entity.SeckillActivity;
import com.mealhub.entity.UserCoupon;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.SeckillActivityMapper;
import com.mealhub.mapper.UserCouponMapper;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 秒杀 MySQL 落库边界测试。
 */
class SeckillClaimServiceTest {

    private SeckillActivityMapper activityMapper;
    private CouponMapper couponMapper;
    private UserCouponMapper userCouponMapper;
    private SeckillClaimService claimService;

    @BeforeEach
    void setUp() {
        activityMapper = mock(SeckillActivityMapper.class);
        couponMapper = mock(CouponMapper.class);
        userCouponMapper = mock(UserCouponMapper.class);
        claimService = new SeckillClaimService(activityMapper, couponMapper, userCouponMapper);
    }

    @Test
    void databaseStockExhaustedDoesNotInsertCoupon() {
        when(activityMapper.getById(1L)).thenReturn(activeActivity());
        when(couponMapper.getById(2L)).thenReturn(seckillCoupon());
        when(activityMapper.decrementStock(anyLong(), any())).thenReturn(0);

        BaseException ex = assertThrows(BaseException.class, () -> claimService.claim(1L, 7L));
        assertEquals(MessageConstant.SECKILL_SOLD_OUT, ex.getMessage());
        verify(userCouponMapper, never()).insert(any(UserCoupon.class));
    }

    @Test
    void duplicateUserCouponIsReported() {
        when(activityMapper.getById(1L)).thenReturn(activeActivity());
        when(couponMapper.getById(2L)).thenReturn(seckillCoupon());
        when(activityMapper.decrementStock(anyLong(), any())).thenReturn(1);
        doThrow(new DuplicateKeyException("duplicate"))
                .when(userCouponMapper).insert(any(UserCoupon.class));

        BaseException ex = assertThrows(BaseException.class, () -> claimService.claim(1L, 7L));
        assertEquals(MessageConstant.SECKILL_DUPLICATE, ex.getMessage());
    }

    private SeckillActivity activeActivity() {
        return SeckillActivity.builder()
                .id(1L)
                .couponId(2L)
                .startTime(LocalDateTime.now().minusMinutes(1))
                .endTime(LocalDateTime.now().plusHours(1))
                .totalStock(5)
                .availableStock(5)
                .status(SeckillActivity.ONLINE)
                .build();
    }

    private Coupon seckillCoupon() {
        return Coupon.builder()
                .id(2L)
                .name("秒杀券")
                .discountAmount(new BigDecimal("2.00"))
                .minAmount(new BigDecimal("5.00"))
                .useStartTime(LocalDateTime.now().minusHours(1))
                .useEndTime(LocalDateTime.now().plusDays(1))
                .isSeckill(1)
                .build();
    }
}
