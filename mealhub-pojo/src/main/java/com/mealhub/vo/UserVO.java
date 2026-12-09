package com.mealhub.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * B 端用户列表/详情返回对象。
 *
 * <p>刻意不包含 openid、身份证号等敏感字段，只暴露用户管理需要的信息。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ApiModel(description = "用户管理返回对象")
public class UserVO implements Serializable {

    @ApiModelProperty("用户 id")
    private Long id;

    @ApiModelProperty("姓名")
    private String name;

    @ApiModelProperty("手机号")
    private String phone;

    @ApiModelProperty("状态：1 正常，0 拉黑")
    private Integer status;

    @ApiModelProperty("注册时间")
    private LocalDateTime createTime;

    @ApiModelProperty("拉黑原因")
    private String blacklistReason;

    @ApiModelProperty("拉黑时间")
    private LocalDateTime blacklistTime;

    @ApiModelProperty("执行拉黑的员工 id")
    private Long operatorId;
}
