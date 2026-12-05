package com.mealhub.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

@Data
@ApiModel(description = "分类分页查询参数")
public class CategoryPageQueryDTO implements Serializable {

    //页码（给缺省值，防止前端未传时 PageHelper 拆箱 NPE）
    @ApiModelProperty("页码")
    private Integer page = 1;

    //每页记录数（给缺省值，防止前端未传时 PageHelper 拆箱 NPE）
    @ApiModelProperty("每页记录数")
    private Integer pageSize = 10;

    //分类名称
    @ApiModelProperty("分类名称")
    private String name;

    //分类类型 1菜品分类  2套餐分类
    @ApiModelProperty("分类类型 1菜品分类  2套餐分类")
    private Integer type;

}
