package com.mealhub.annotation;

import com.mealhub.enumeration.OperationType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

//指定这个注解只能用在方法上
@Target(ElementType.METHOD)
//指定这个注解在运行时保留(在运行时可以通过反射获取到这个注解)
@Retention(RetentionPolicy.RUNTIME)
public @interface AutoFill {

    //数据库操作类型，用初始工程预留的枚举，避免用字符串魔法值
    OperationType value();
}
