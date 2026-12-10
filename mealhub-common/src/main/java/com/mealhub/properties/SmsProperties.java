package com.mealhub.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * B 端短信验证码配置。
 * 只放验证码策略，不保存任何短信服务商密钥。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mealhub.sms")
public class SmsProperties {

    /** 是否启用开发环境 Mock 短信；生产必须为 false */
    private boolean mock = false;

    /** 验证码有效期（秒） */
    private int codeTtlSeconds = 300;

    /** 同一手机号发送间隔（秒） */
    private int sendIntervalSeconds = 60;

    /** 同一手机号每日发送上限 */
    private int dailyLimit = 10;

    /** 连续验证码错误上限 */
    private int maxFailures = 5;

    /** 错误次数达到上限后的锁定时间（秒） */
    private int lockSeconds = 900;
}
