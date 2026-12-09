package com.mealhub.exception;

/**
 * C 端用户已被拉黑时抛出。
 * 登录接口和 JWT 拦截器都会使用该异常拒绝请求。
 */
public class UserBlacklistedException extends BaseException {

    public UserBlacklistedException() {
    }

    public UserBlacklistedException(String msg) {
        super(msg);
    }
}
