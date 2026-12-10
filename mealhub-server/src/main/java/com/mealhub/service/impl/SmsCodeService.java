package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.exception.BaseException;
import com.mealhub.properties.SmsProperties;
import com.mealhub.service.SmsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * B 端员工短信验证码的 Redis 存取、频率限制和一次性校验。
 *
 * <p>验证码使用 StringRedisTemplate 保存原始字符串；Redis 3.2 不支持 GETDEL，
 * 因此用一段只做 GET/比较/DEL 的 Lua 保证验证码只能成功消费一次。</p>
 */
@Service
@Slf4j
public class SmsCodeService {

    private static final String CODE_KEY_PREFIX = "mealhub:sms:code:employee:";
    private static final String SEND_KEY_PREFIX = "mealhub:sms:send:employee:";
    private static final String DAY_KEY_PREFIX = "mealhub:sms:day:employee:";
    private static final String FAIL_KEY_PREFIX = "mealhub:sms:fail:employee:";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    /**
     * 原子比较并删除验证码：
     * 1 成功消费，-1 验证码错误，0 验证码不存在或已过期。
     */
    private static final DefaultRedisScript<Long> VERIFY_AND_DELETE_SCRIPT;

    static {
        VERIFY_AND_DELETE_SCRIPT = new DefaultRedisScript<>();
        VERIFY_AND_DELETE_SCRIPT.setResultType(Long.class);
        VERIFY_AND_DELETE_SCRIPT.setScriptText(
                "local value = redis.call('GET', KEYS[1])\n" +
                        "if not value then return 0 end\n" +
                        "if value ~= ARGV[1] then return -1 end\n" +
                        "redis.call('DEL', KEYS[1])\n" +
                        "return 1\n"
        );
    }

    private final StringRedisTemplate stringRedisTemplate;
    private final SmsService smsService;
    private final SmsProperties smsProperties;

    public SmsCodeService(StringRedisTemplate stringRedisTemplate,
                          SmsService smsService,
                          SmsProperties smsProperties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.smsService = smsService;
        this.smsProperties = smsProperties;
    }

    /**
     * 发送验证码：检查冷却和日上限，生成随机码，写 Redis 后调用短信服务。
     * 短信发送失败会删除刚写入的验证码，避免留下可用码。
     *
     * @param phone 员工手机号
     */
    public void sendCode(String phone) {
        String sendKey = SEND_KEY_PREFIX + phone;
        String dayKey = DAY_KEY_PREFIX + phone + ":" + LocalDate.now().format(DAY_FORMAT);

        try {
            // 检查发送频率
            Boolean first = stringRedisTemplate.opsForValue().setIfAbsent(
                    sendKey, "1", smsProperties.getSendIntervalSeconds(), TimeUnit.SECONDS);
            if (!Boolean.TRUE.equals(first)) {
                throw new BaseException(MessageConstant.SMS_CODE_SEND_TOO_FREQUENT);
            }

            // 检查日发送上限
            Long todayCount = stringRedisTemplate.opsForValue().increment(dayKey);
            if (todayCount != null && todayCount == 1L) {
                stringRedisTemplate.expire(dayKey, Duration.ofDays(1));
            }
            if (todayCount != null && todayCount > smsProperties.getDailyLimit()) {
                throw new BaseException(MessageConstant.SMS_CODE_DAILY_LIMIT);
            }

            // 生成并保存验证码
            String code = generateCode();
            stringRedisTemplate.opsForValue().set(
                    CODE_KEY_PREFIX + phone,
                    code,
                    smsProperties.getCodeTtlSeconds(),
                    TimeUnit.SECONDS
            );

            // 调用短信服务发送验证码
            try {
                smsService.sendLoginCode(phone, code);
            } catch (BaseException e) {
                stringRedisTemplate.delete(CODE_KEY_PREFIX + phone);
                throw e;
            // 捕获短信发送运行时异常，删除刚写入的验证码
            } catch (RuntimeException e) {
                stringRedisTemplate.delete(CODE_KEY_PREFIX + phone);
                log.error("短信发送失败，已删除验证码: phone={}", phone, e);
                throw new BaseException(MessageConstant.SMS_CODE_SEND_FAILED);
            }
        } catch (BaseException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("短信验证码 Redis 操作失败: phone={}", phone, e);
            throw new BaseException(MessageConstant.SMS_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * 校验并一次性消费验证码。
     *
     * @param phone 员工手机号
     * @param code  用户输入验证码
     * @return 成功返回 true；失败抛出业务异常
     */
    public boolean verifyAndConsume(String phone, String code) {
        String codeKey = CODE_KEY_PREFIX + phone;
        String failKey = FAIL_KEY_PREFIX + phone;

        try {
            // 检查失败次数
            String failures = stringRedisTemplate.opsForValue().get(failKey);
            if (failures != null && parseCount(failures) >= smsProperties.getMaxFailures()) {
                throw new BaseException(MessageConstant.SMS_CODE_ATTEMPT_LIMIT);
            }

            // 校验验证码
            Long result = stringRedisTemplate.execute(
                    VERIFY_AND_DELETE_SCRIPT,
                    Collections.singletonList(codeKey),
                    code
            );

            // 验证码正确，清除失败次数
            if (Long.valueOf(1L).equals(result)) {
                stringRedisTemplate.delete(failKey);
                return true;
            }

            if (Long.valueOf(-1L).equals(result)) {
                // 验证码错误，增加失败次数
                Long count = stringRedisTemplate.opsForValue().increment(failKey);
                if (count != null && count == 1L) {
                    // 失败次数第一次增加，设置过期时间
                    stringRedisTemplate.expire(failKey, smsProperties.getLockSeconds(), TimeUnit.SECONDS);
                }
                if (count != null && count >= smsProperties.getMaxFailures()) {
                    // 达到最大失败次数，删除验证码并设置过期时间
                    stringRedisTemplate.delete(codeKey);
                    stringRedisTemplate.expire(failKey, smsProperties.getLockSeconds(), TimeUnit.SECONDS);
                    throw new BaseException(MessageConstant.SMS_CODE_ATTEMPT_LIMIT);
                }
            }

            // 验证码不存在或已过期
            throw new BaseException(MessageConstant.SMS_CODE_INVALID);
        } catch (BaseException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("短信验证码 Redis 校验失败: phone={}", phone, e);
            throw new BaseException(MessageConstant.SMS_SERVICE_UNAVAILABLE);
        }
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private int parseCount(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
