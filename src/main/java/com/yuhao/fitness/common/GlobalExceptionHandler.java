package com.yuhao.fitness.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 * <p>
 * 约定：页面请求（Accept 含 text/html）转发到 templates/error 下的错误页；
 * 其余请求（接口调用）返回统一的 {@link Result} JSON。
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：返回对应业务码 */
    @ExceptionHandler(BizException.class)
    public Object handleBizException(BizException ex, HttpServletRequest request) {
        log.warn("业务异常 code={}, message={}, uri={}", ex.getCode(), ex.getMessage(), request.getRequestURI());
        if (isPageRequest(request)) {
            return errorView(ex.getCode(), ex.getMessage());
        }
        return ResponseEntity.status(resolveHttpStatus(ex.getCode()))
                .body(Result.fail(ex.getCode(), ex.getMessage()));
    }

    /** 表单/参数校验失败：拼接字段错误信息 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Object handleBindException(BindException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getAllErrors().stream()
                .map(this::formatError)
                .distinct()
                .collect(Collectors.joining("；"));
        if (message.isEmpty()) {
            message = ResultCode.PARAM_ERROR.getMessage();
        }
        if (isPageRequest(request)) {
            return errorView(ResultCode.PARAM_ERROR.getCode(), message);
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.fail(ResultCode.PARAM_ERROR, message));
    }

    /** 上传文件超过限制 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object handleMaxUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        log.warn("上传文件过大：{}", ex.getMessage());
        String message = "上传文件过大";
        if (isPageRequest(request)) {
            return errorView(ResultCode.PARAM_ERROR.getCode(), message);
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.fail(ResultCode.PARAM_ERROR, message));
    }

    /** 无权限访问（方法级鉴权抛出） */
    @ExceptionHandler(AccessDeniedException.class)
    public Object handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("无权访问 uri={}", request.getRequestURI());
        if (isPageRequest(request)) {
            return errorView(ResultCode.FORBIDDEN.getCode(), ResultCode.FORBIDDEN.getMessage());
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Result.fail(ResultCode.FORBIDDEN));
    }

    /** 静态资源/路径不存在：交给 404 处理，避免被兜底异常吞成 500 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public Object handleNotFound(Exception ex, HttpServletRequest request) {
        log.warn("资源不存在 uri={}", request.getRequestURI());
        if (isPageRequest(request)) {
            return errorView(ResultCode.NOT_FOUND.getCode(), ResultCode.NOT_FOUND.getMessage());
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Result.fail(ResultCode.NOT_FOUND));
    }

    /** 兜底异常：打印堆栈，返回 500 */
    @ExceptionHandler(Exception.class)
    public Object handleException(Exception ex, HttpServletRequest request) {
        log.error("系统异常 uri={}", request.getRequestURI(), ex);
        if (isPageRequest(request)) {
            return errorView(ResultCode.BIZ_ERROR.getCode(), "系统繁忙，请稍后重试");
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(ResultCode.BIZ_ERROR));
    }

    private String formatError(ObjectError error) {
        if (error instanceof FieldError fieldError) {
            return fieldError.getField() + "：" + fieldError.getDefaultMessage();
        }
        return error.getDefaultMessage();
    }

    /** 判断是否浏览器页面请求 */
    private boolean isPageRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("text/html");
    }

    /** 组装错误页面视图，并设置对应 HTTP 状态码 */
    private ModelAndView errorView(Integer code, String message) {
        HttpStatus status = resolveHttpStatus(code);
        String viewName;
        if (status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN) {
            viewName = "error/403";
        } else if (status == HttpStatus.NOT_FOUND) {
            viewName = "error/404";
        } else {
            viewName = "error/500";
        }
        ModelAndView modelAndView = new ModelAndView(viewName);
        modelAndView.addObject("message", message);
        modelAndView.setStatus(status);
        return modelAndView;
    }

    /** 业务码 → HTTP 状态码：标准码直接映射，业务码（1xxx）按 200 返回由前端读取 code */
    private HttpStatus resolveHttpStatus(Integer code) {
        if (code == null) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return switch (code) {
            case 200 -> HttpStatus.OK;
            case 400 -> HttpStatus.BAD_REQUEST;
            case 401 -> HttpStatus.UNAUTHORIZED;
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 500 -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> code >= 1000 ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}
