package com.mealhub.service;

/**
 * 短信发送抽象。
 *
 * <p>验证码业务只依赖该接口，不直接依赖具体短信服务商。
 * 当前开发环境使用 Mock 实现；生产环境需提供真实实现，未配置时必须明确失败。</p>
 */
public interface SmsService {

    /**
     * 发送员工登录验证码。
     *
     * @param phone 员工手机号
     * @param code  验证码
     */
    void sendLoginCode(String phone, String code);
}
