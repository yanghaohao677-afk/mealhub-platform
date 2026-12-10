package com.mealhub.service.impl;

import com.mealhub.constant.MessageConstant;
import com.mealhub.exception.BaseException;
import com.mealhub.service.SmsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 未配置真实短信服务商时的兜底实现。
 *
 * <p>不会静默使用 Mock，也不会假装发送成功；调用时明确抛出“短信服务暂不可用”。</p>
 */
@Service
@ConditionalOnProperty(prefix = "mealhub.sms", name = "mock", havingValue = "false", matchIfMissing = true)
public class UnavailableSmsService implements SmsService {

    @Override
    public void sendLoginCode(String phone, String code) {
        throw new BaseException(MessageConstant.SMS_SERVICE_UNAVAILABLE);
    }
}
