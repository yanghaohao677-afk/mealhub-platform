package com.mealhub.exception;

/**
 * C 端用户不存在时抛出。
 * 用于拦截已删除用户仍然持有旧 JWT 的场景。
 */
public class UserNotFoundException extends BaseException {

    public UserNotFoundException() {
    }

    public UserNotFoundException(String msg) {
        super(msg);
    }
}
