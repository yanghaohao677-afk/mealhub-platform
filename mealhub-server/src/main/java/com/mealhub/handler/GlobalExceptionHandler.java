package com.mealhub.handler;

import com.mealhub.constant.MessageConstant;
import com.mealhub.exception.BaseException;
import com.mealhub.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 全局异常处理器，处理项目中抛出的业务异常
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 捕获业务异常
     * @param ex
     * @return
     */
    @ExceptionHandler
    public Result exceptionHandler(BaseException ex){
        log.error("异常信息：{}", ex.getMessage());
        return Result.error(ex.getMessage());
    }

    /**
     * 兜底：处理未预期的系统异常，保证统一响应 Result 格式
     * @param ex
     * @return
     */
    @ExceptionHandler(Exception.class)
    public Result exceptionHandler(Exception ex){
        log.error("系统异常：{}", ex.getMessage(), ex);
        return Result.error(MessageConstant.UNKNOWN_ERROR);
    }

    /**
     * 唯一索引冲突兜底：并发"先查后插"竞态撞库时，给出可读提示而非"未知错误"
     * @param ex
     * @return
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result duplicateKeyExceptionHandler(DuplicateKeyException ex) {
        log.warn("唯一约束冲突（并发重复提交）：{}", ex.getMessage());
        return Result.error("操作过于频繁或数据已存在，请刷新后重试");
    }

    /**
     * 上传文件超过 max-file-size 时，在进入 Controller 之前就会被拦截，需单独给出提示
     * @param ex
     * @return
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result maxUploadSizeExceededExceptionHandler(MaxUploadSizeExceededException ex) {
        log.warn("上传文件超出大小限制：{}", ex.getMessage());
        return Result.error("图片大小不能超过2M");
    }
}
