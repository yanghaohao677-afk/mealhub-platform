package com.mealhub.service.impl;

import com.mealhub.service.SmsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 开发/本地环境的 Mock 短信实现。
 *
 * <p>只在 dev/local 且 mealhub.sms.mock=true 时生效；验证码随机生成，
 * 仅打印到本地日志用于调试，不通过接口返回，也不存在固定万能验证码。</p>
 */
@Service
@Profile({"dev", "local"})
@ConditionalOnProperty(prefix = "mealhub.sms", name = "mock", havingValue = "true")
@Slf4j
public class MockSmsService implements SmsService {

    @Override
    public void sendLoginCode(String phone, String code) {
        // 仅开发/本地生效；生产不得打印验证码
        log.warn("[MOCK SMS] employee login code, phone={}, code={}", phone, code);
    }
}
