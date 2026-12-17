package com.ruoyi.framework.web.exception;

import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.UncategorizedSQLException;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.exception.DemoModeException;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.html.EscapeUtil;

/**
 * 全局异常处理器
 * 
 * @author ruoyi
 */
@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 权限校验异常
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<AjaxResult> handleAccessDeniedException(AccessDeniedException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',权限校验失败'{}'", requestURI, e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(AjaxResult.error(HttpStatus.FORBIDDEN, "没有权限，请联系管理员授权"));
    }

    /**
     * 请求方式不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<AjaxResult> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e,
            HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',不支持'{}'请求", requestURI, e.getMethod());
        return ResponseEntity.status(405).body(AjaxResult.error(405, e.getMessage()));
    }

    /**
     * 请求体无法解析或缺少必填查询参数。
     */
    @ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
        org.springframework.web.multipart.support.MissingServletRequestPartException.class,
        org.springframework.web.multipart.MultipartException.class })
    public ResponseEntity<AjaxResult> handleBadRequest(Exception e, HttpServletRequest request)
    {
        log.warn("请求地址'{}',请求参数无效: {}", request.getRequestURI(), e.getMessage());
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, "请求参数格式错误"));
    }

    @ExceptionHandler({ com.ruoyi.common.exception.file.InvalidExtensionException.class,
        com.ruoyi.common.exception.file.FileNameLengthLimitExceededException.class,
        com.ruoyi.common.exception.file.FileSizeLimitExceededException.class })
    public ResponseEntity<AjaxResult> handleInvalidUpload(Exception e)
    {
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, "上传文件格式、名称或大小不符合要求"));
    }

    /**
     * 超出服务端允许的上传大小。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<AjaxResult> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e,
            HttpServletRequest request)
    {
        log.warn("请求地址'{}',上传文件过大", request.getRequestURI());
        return ResponseEntity.status(413).body(AjaxResult.error(413, "上传文件过大"));
    }

    /**
     * 唯一约束、检查约束等业务数据冲突，不应向客户端暴露 SQL 细节。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AjaxResult> handleDataIntegrityViolation(DataIntegrityViolationException e,
            HttpServletRequest request)
    {
        log.warn("请求地址'{}',数据约束校验失败", request.getRequestURI());
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, "提交的数据不符合业务约束"));
    }

    /** MySQL 8 将 CHECK 约束冲突报告为 3819，Spring 5 未将其统一翻译为 DataIntegrityViolationException。 */
    @ExceptionHandler(UncategorizedSQLException.class)
    public ResponseEntity<AjaxResult> handleUncategorizedSQLException(UncategorizedSQLException e,
            HttpServletRequest request)
    {
        if (e.getSQLException() != null && e.getSQLException().getErrorCode() == 3819)
        {
            log.warn("请求地址'{}',数据检查约束校验失败", request.getRequestURI());
            return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, "提交的数据不符合业务约束"));
        }
        log.error("请求地址'{}',发生未分类数据库异常", request.getRequestURI(), e);
        return ResponseEntity.status(HttpStatus.ERROR).body(AjaxResult.error(HttpStatus.ERROR, "系统内部错误"));
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<AjaxResult> handleServiceException(ServiceException e, HttpServletRequest request)
    {
        log.error(e.getMessage(), e);
        Integer code = e.getCode();
        int status = StringUtils.isNotNull(code) && code >= 400 && code <= 599 ? code : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(AjaxResult.error(status, e.getMessage()));
    }

    /**
     * 请求路径中缺少必需的路径变量
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<AjaxResult> handleMissingPathVariableException(MissingPathVariableException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求路径中缺少必需的路径变量'{}',发生系统异常.", requestURI, e);
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST,
                String.format("请求路径中缺少必需的路径变量[%s]", e.getVariableName())));
    }

    /**
     * 请求参数类型不匹配
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<AjaxResult> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        String value = Convert.toStr(e.getValue());
        if (StringUtils.isNotEmpty(value))
        {
            value = EscapeUtil.clean(value);
        }
        log.error("请求参数类型不匹配'{}',发生系统异常.", requestURI, e);
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST,
                String.format("请求参数类型不匹配，参数[%s]要求类型为：'%s'，但输入值为：'%s'", e.getName(), e.getRequiredType().getName(), value)));
    }

    /**
     * 拦截未知的运行时异常
     */
    @ExceptionHandler(com.ruoyi.common.exception.user.UserException.class)
    public ResponseEntity<AjaxResult> handleUserException(com.ruoyi.common.exception.user.UserException e)
    {
        // Expected authentication failures must not become generic HTTP 500 errors.
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, e.getMessage()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<AjaxResult> handleRuntimeException(RuntimeException e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生未知异常.", requestURI, e);
        return ResponseEntity.status(HttpStatus.ERROR).body(AjaxResult.error(HttpStatus.ERROR, "系统内部错误"));
    }

    /**
     * 系统异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<AjaxResult> handleException(Exception e, HttpServletRequest request)
    {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生系统异常.", requestURI, e);
        return ResponseEntity.status(HttpStatus.ERROR).body(AjaxResult.error(HttpStatus.ERROR, "系统内部错误"));
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<AjaxResult> handleBindException(BindException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getAllErrors().get(0).getDefaultMessage();
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, message));
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AjaxResult> handleMethodArgumentNotValidException(MethodArgumentNotValidException e)
    {
        log.error(e.getMessage(), e);
        String message = e.getBindingResult().getFieldError().getDefaultMessage();
        return ResponseEntity.badRequest().body(AjaxResult.error(HttpStatus.BAD_REQUEST, message));
    }

    /**
     * 演示模式异常
     */
    @ExceptionHandler(DemoModeException.class)
    public ResponseEntity<AjaxResult> handleDemoModeException(DemoModeException e)
    {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(AjaxResult.error(HttpStatus.FORBIDDEN, "演示模式，不允许操作"));
    }
}
