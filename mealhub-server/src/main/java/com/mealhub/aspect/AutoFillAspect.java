package com.mealhub.aspect;

import com.mealhub.annotation.AutoFill;
import com.mealhub.constant.AutoFillConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.enumeration.OperationType;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

/**
 * 公共字段自动填充的切面
 */
@Aspect
@Component
@Slf4j
public class AutoFillAspect {

    /**
     * 切点
     */
    @Pointcut("execution(* com.mealhub.service.*Service.*(..)) && @annotation(com.mealhub.annotation.AutoFill)")
    public void autoFillPointCut() {
    }

    /**
     * 在切点之前执行
     */
    @Before("autoFillPointCut()")
    public void autoFill(JoinPoint joinPoint) {
        log.info("进行公共字段自动填充...");

        //获取当前被拦截方法的数据库操作类型

        //获取当前被拦截方法的签名
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        //获取当前被拦截方法上的AutoFill注解
        AutoFill autoFill = signature.getMethod().getAnnotation(AutoFill.class);
        //获取当前被拦截方法上的AutoFill注解的value属性
        OperationType operationType = autoFill.value();

        //获取方法参数-这里我们软约定第一个参数就是需要填充的公共字段的对象
        Object[] args = joinPoint.getArgs();
        if(args == null || args.length == 0)
            return;
        Object entity = args[0];

        //准备需要填充的字段
        LocalDateTime now = LocalDateTime.now();
        Long currentId = BaseContext.getCurrentId();

        //根据数据库操作类型，进行公共字段的填充
        try{
            if(operationType == OperationType.INSERT){
                invokeSetter(entity, AutoFillConstant.SET_CREATE_TIME, LocalDateTime.class, now);
                invokeSetter(entity, AutoFillConstant.SET_CREATE_USER, Long.class, currentId);
                invokeSetter(entity, AutoFillConstant.SET_UPDATE_TIME, LocalDateTime.class, now);
                invokeSetter(entity, AutoFillConstant.SET_UPDATE_USER, Long.class, currentId);
            }else if(operationType == OperationType.UPDATE){
                invokeSetter(entity, AutoFillConstant.SET_UPDATE_TIME, LocalDateTime.class, now);
                invokeSetter(entity, AutoFillConstant.SET_UPDATE_USER, Long.class, currentId);
            }
        } catch (Exception e) {
            log.error("公共字段自动填充失败", e);
            throw new RuntimeException("公共字段自动填充失败", e);
        }
    }

    private void invokeSetter(Object entity, String setterName, Class<?> paramType, Object paramValue) throws Exception {
        Method method = entity.getClass().getDeclaredMethod(setterName, paramType);
        method.invoke(entity, paramValue);
    }
}
