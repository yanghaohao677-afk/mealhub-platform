package com.mealhub.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * B 端用户分页查询条件。
 * 只提供常用筛选，避免把 openid、身份证号等敏感字段作为查询入口。
 */
@Data
public class UserPageQueryDTO implements Serializable {

    /** 手机号，支持模糊查询 */
    private String phone;

    /** 用户状态：1 正常，0 拉黑；为空表示全部 */
    private Integer status;

    /** 页码 */
    private int page;

    /** 每页条数 */
    private int pageSize;
}
