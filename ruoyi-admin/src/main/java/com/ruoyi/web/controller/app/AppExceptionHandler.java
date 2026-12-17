package com.ruoyi.web.controller.app;

import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.exception.ServiceException;

/**
 * 用户端接口异常处理
 *
 * /app/** 是匿名开放的，不能把 SQL、堆栈、jar 路径这类内部信息回给调用方。
 * 业务异常（ServiceException）的文案是写给用户看的，原样返回；
 * 其余异常只记服务端日志，对外统一给一句提示。
 *
 * @author feiying
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.ruoyi.web.controller.app")
public class AppExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(AppExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AjaxResult> handleException(Exception e, HttpServletRequest request)
    {
        if (e instanceof ServiceException)
        {
            ServiceException se = (ServiceException) e;
            int code = se.getCode() == null ? 400 : se.getCode();
            return ResponseEntity.status(code >= 400 && code <= 599 ? code : 400)
                    .body(AjaxResult.error(code, se.getMessage()));
        }
        if (e instanceof MethodArgumentNotValidException)
        {
            MethodArgumentNotValidException validation = (MethodArgumentNotValidException) e;
            String message = validation.getBindingResult().getFieldErrors().isEmpty() ? "请求参数不合法"
                    : validation.getBindingResult().getFieldErrors().get(0).getDefaultMessage();
            return ResponseEntity.badRequest().body(AjaxResult.error(400, message));
        }
        if (e instanceof BindException || e instanceof HttpMessageNotReadableException
                || e instanceof MissingServletRequestParameterException
                || e instanceof MethodArgumentTypeMismatchException)
        {
            return ResponseEntity.badRequest().body(AjaxResult.error(400, "请求参数格式错误"));
        }
        log.error("用户端接口异常，请求地址'{}'", request.getRequestURI(), e);
        return ResponseEntity.status(500).body(AjaxResult.error("服务繁忙，请稍后重试"));
    }
}
