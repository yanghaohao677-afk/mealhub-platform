package com.mealhub.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户状态：正常 */
    public static final Integer NORMAL = 1;

    /** 用户状态：已拉黑 */
    public static final Integer BLACKLISTED = 0;

    private Long id;

    //微信用户唯一标识
    private String openid;

    //姓名
    private String name;

    //手机号
    private String phone;

    //性别 0 女 1 男
    private String sex;

    //身份证号
    private String idNumber;

    //头像
    private String avatar;

    //注册时间
    private LocalDateTime createTime;

    //用户状态：1 正常，0 拉黑
    private Integer status;

    //拉黑原因
    private String blacklistReason;

    //拉黑时间
    private LocalDateTime blacklistTime;

    //执行拉黑操作的 B 端员工 id
    private Long operatorId;
}
