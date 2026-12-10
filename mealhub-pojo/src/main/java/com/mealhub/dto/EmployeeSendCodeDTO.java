package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端员工发送短信验证码请求。
 */
@Data
public class EmployeeSendCodeDTO implements Serializable {

    /** 员工手机号 */
    private String phone;
}
