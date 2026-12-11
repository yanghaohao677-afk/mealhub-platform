package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.entity.SeckillActivity;
import com.mealhub.exception.BaseException;
import com.mealhub.mapper.CouponMapper;
import com.mealhub.mapper.SeckillActivityMapper;
import com.mealhub.service.impl.SeckillClaimService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SeckillService 的 Redis 结果分支单元测试，不依赖真实 Redis/MySQL。
 */
class SeckillServiceImplTest {

    private SeckillActivityMapper activityMapper;
    private CouponMapper couponMapper;
    private SeckillClaimService claimService;
    private StringRedisTemplate redisTemplate;
    private SeckillServiceImpl seckillService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        activityMapper = mock(SeckillActivityMapper.class);
        couponMapper = mock(CouponMapper.class);
        claimService = mock(SeckillClaimService.class);
        redisTemplate = mock(StringRedisTemplate.class);
        seckillService = new SeckillServiceImpl(activityMapper, couponMapper, claimService, redisTemplate);
        BaseContext.setCurrentId(7L);
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    @Test
    void soldOutResultDoesNotWriteMysql() {
        when(activityMapper.getById(1L)).thenReturn(activeActivity());
        when(redisTemplate.hasKey(anyString())).thenReturn(true);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(-1L);

        BaseException ex = assertThrows(BaseException.class, () -> seckillService.participate(1L));
        assertEquals(MessageConstant.SECKILL_SOLD_OUT, ex.getMessage());
        verify(claimService, never()).claim(any(), any());
    }

    @Test
    void duplicateResultDoesNotWriteMysql() {
        when(activityMapper.getById(1L)).thenReturn(activeActivity());
        when(redisTemplate.hasKey(anyString())).thenReturn(true);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(-2L);

        BaseException ex = assertThrows(BaseException.class, () -> seckillService.participate(1L));
        assertEquals(MessageConstant.SECKILL_DUPLICATE, ex.getMessage());
        verify(claimService, never()).claim(any(), any());
    }

    @Test
    void successfulRedisReservationCallsMysqlClaim() {
        when(activityMapper.getById(1L)).thenReturn(activeActivity());
        when(redisTemplate.hasKey(anyString())).thenReturn(true);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);
        doNothing().when(claimService).claim(1L, 7L);

        seckillService.participate(1L);

        verify(claimService).claim(1L, 7L);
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
}
