package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端员工短信验证码登录请求。
 */
@Data
public class EmployeeLoginByCodeDTO implements Serializable {

    /** 员工手机号 */
    private String phone;

    /** 短信验证码 */
    private String code;
}
