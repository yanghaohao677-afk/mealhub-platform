package com.mealhub.exception;

import com.mealhub.exception.BaseException;

public class UsernameExistException extends BaseException {
    public UsernameExistException(String msg) {
        super(msg);
    }
}