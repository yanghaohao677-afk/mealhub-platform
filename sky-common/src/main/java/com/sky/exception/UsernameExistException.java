package com.sky.exception;

import com.sky.exception.BaseException;

public class UsernameExistException extends BaseException {
    public UsernameExistException(String msg) {
        super(msg);
    }
}