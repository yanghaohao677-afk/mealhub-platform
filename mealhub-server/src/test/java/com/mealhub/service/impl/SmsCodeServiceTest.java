package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.exception.BaseException;
import com.mealhub.properties.SmsProperties;
import com.mealhub.service.SmsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SmsCodeService 单元测试：不启动 Spring，不依赖真实 MySQL/Redis。
 */
class SmsCodeServiceTest {

    private static final String PHONE = "13800000000";
    private static final String CODE_KEY = "mealhub:sms:code:employee:" + PHONE;
    private static final String SEND_KEY = "mealhub:sms:send:employee:" + PHONE;
    private static final String FAIL_KEY = "mealhub:sms:fail:employee:" + PHONE;

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private SmsService smsService;
    private SmsProperties properties;
    private SmsCodeService smsCodeService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        smsService = mock(SmsService.class);
        properties = new SmsProperties();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        smsCodeService = new SmsCodeService(redisTemplate, smsService, properties);
    }

    @Test
    void sendCodeCreatesRandomSixDigitCode() {
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(true);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        doNothing().when(valueOperations).set(anyString(), anyString(), anyLong(), eq(TimeUnit.SECONDS));

        smsCodeService.sendCode(PHONE);

        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(smsService).sendLoginCode(eq(PHONE), codeCaptor.capture());
        assertTrue(codeCaptor.getValue().matches("\\d{6}"));
        verify(valueOperations).set(eq(CODE_KEY), eq(codeCaptor.getValue()), eq(300L), eq(TimeUnit.SECONDS));
    }

    @Test
    void sendCodeRejectsTooFrequentRequest() {
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(false);

        BaseException ex = assertThrows(BaseException.class, () -> smsCodeService.sendCode(PHONE));
        assertEquals(MessageConstant.SMS_CODE_SEND_TOO_FREQUENT, ex.getMessage());
        verify(smsService, never()).sendLoginCode(anyString(), anyString());
    }

    @Test
    void sendCodeRejectsDailyLimit() {
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(true);
        when(valueOperations.increment(anyString())).thenReturn(11L);

        BaseException ex = assertThrows(BaseException.class, () -> smsCodeService.sendCode(PHONE));
        assertEquals(MessageConstant.SMS_CODE_DAILY_LIMIT, ex.getMessage());
        verify(smsService, never()).sendLoginCode(anyString(), anyString());
    }

    @Test
    void sendCodeCleansCodeWhenSmsFails() {
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(true);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        doNothing().when(valueOperations).set(anyString(), anyString(), anyLong(), eq(TimeUnit.SECONDS));
        doThrow(new RuntimeException("provider down")).when(smsService).sendLoginCode(anyString(), anyString());

        BaseException ex = assertThrows(BaseException.class, () -> smsCodeService.sendCode(PHONE));
        assertEquals(MessageConstant.SMS_CODE_SEND_FAILED, ex.getMessage());
        verify(redisTemplate).delete(CODE_KEY);
    }

    @Test
    void correctCodeIsConsumedOnce() {
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);

        assertTrue(smsCodeService.verifyAndConsume(PHONE, "123456"));
        verify(redisTemplate).delete(FAIL_KEY);
    }

    @Test
    void wrongCodeIncrementsFailureCount() {
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(-1L);
        when(valueOperations.increment(FAIL_KEY)).thenReturn(1L);

        BaseException ex = assertThrows(BaseException.class,
                () -> smsCodeService.verifyAndConsume(PHONE, "000000"));
        assertEquals(MessageConstant.SMS_CODE_INVALID, ex.getMessage());
        verify(redisTemplate).expire(eq(FAIL_KEY), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void fifthWrongCodeDeletesCodeAndLocks() {
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(-1L);
        when(valueOperations.increment(FAIL_KEY)).thenReturn(5L);

        BaseException ex = assertThrows(BaseException.class,
                () -> smsCodeService.verifyAndConsume(PHONE, "000000"));
        assertEquals(MessageConstant.SMS_CODE_ATTEMPT_LIMIT, ex.getMessage());
        verify(redisTemplate).delete(CODE_KEY);
        verify(redisTemplate).expire(eq(FAIL_KEY), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void maxFailuresLocksBeforeCheckingCode() {
        when(valueOperations.get(FAIL_KEY)).thenReturn("5");

        BaseException ex = assertThrows(BaseException.class,
                () -> smsCodeService.verifyAndConsume(PHONE, "123456"));
        assertEquals(MessageConstant.SMS_CODE_ATTEMPT_LIMIT, ex.getMessage());
        verify(redisTemplate, never()).execute(any(RedisScript.class), anyList(), any());
    }

    @Test
    void redisFailureFailsClosed() {
        when(valueOperations.get(FAIL_KEY)).thenThrow(new RuntimeException("redis down"));

        BaseException ex = assertThrows(BaseException.class,
                () -> smsCodeService.verifyAndConsume(PHONE, "123456"));
        assertEquals(MessageConstant.SMS_SERVICE_UNAVAILABLE, ex.getMessage());
    }
}
