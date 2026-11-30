package com.spy.server.exception;

import com.spy.server.common.BaseResponse;
import com.spy.server.common.ErrorCode;
import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.utils.ResultUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public BaseResponse businessExceptionHandler(BusinessException e) {
        TraceContextHolder.markFailure(e);
        log.warn("捕获业务异常：异常编码={}，异常信息={}", e.getCode(), e.getMessage());
        return ResultUtil.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    public BaseResponse runtimeExceptionHandler(RuntimeException e) {
        TraceContextHolder.markFailure(e);
        log.error("捕获运行时异常：异常类型={}，异常信息={}", e.getClass().getSimpleName(), e.getMessage(), e);
        return ResultUtil.error(ErrorCode.SYSTEM_ERROR, e.getMessage());
    }
}
