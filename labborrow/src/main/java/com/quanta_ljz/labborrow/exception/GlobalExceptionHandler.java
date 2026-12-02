package com.quanta_ljz.labborrow.exception;

import com.quanta_ljz.labborrow.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 数据库不可用：连不上库、SQL 执行失败、账号密码错误等。
     * <p>前端只拿到 503 + 一句通用提示，具体原因（账号、SQL、表名等）只写日志；
     * 前端拿到的 traceId 与日志里的 traceId 一致，报障时据此定位。
     */
    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public Result<Void> handleDataAccessException(DataAccessException e) {
        Result<Void> body = Result.error("SERVICE_UNAVAILABLE", "数据库暂时不可用，请稍后重试");
        log.error("数据库访问异常 [{}]，请检查数据库是否启动、账号密码是否正确、网络是否可达", body.getTraceId(), e);
        return body;
    }

    /**
     * 路径不存在：静态资源或接口找不到时返回 404，别被下面的兜底当成服务器错误。
     */
    @ExceptionHandler({ NoResourceFoundException.class, NoHandlerFoundException.class })
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNotFound(Exception e) {
        Result<Void> body = Result.error("NOT_FOUND", "请求的资源不存在");
        log.warn("路径不存在 [{}]: {}", body.getTraceId(), e.getMessage());
        return body;
    }

    /**
     * 兜底异常：不把 e.getMessage() 回给前端，避免泄露 SQL、表名、账号等内部细节。
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        Result<Void> body = Result.error("INTERNAL_ERROR", "服务器内部错误，请稍后重试");
        log.error("系统异常 [{}]", body.getTraceId(), e);
        return body;
    }
}
