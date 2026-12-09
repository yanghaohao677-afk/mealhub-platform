package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端拉黑用户请求。
 */
@Data
public class UserBlacklistDTO implements Serializable {

    /** 拉黑原因，必填，最长 255 个字符 */
    private String reason;
}
