package com.yuhao.fitness.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 * <p>
 * 约定：
 * 1) 页面请求（Accept 含 text/html）渲染 templates/error 下的错误页，HTTP 状态统一为 4xx/5xx；
 * 2) 接口请求返回统一的 {@link Result} JSON，业务码（1xxx）以 HTTP 200 承载。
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
        return json(resolveHttpStatus(ex.getCode()), Result.fail(ex.getCode(), ex.getMessage()), request);
    }

    /** 表单绑定/参数校验失败：拼接字段错误信息 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Object handleBindException(BindException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getAllErrors().stream()
                .map(this::formatError)
                .distinct()
                .collect(Collectors.joining("；"));
        if (message.isEmpty()) {
            message = ResultCode.PARAM_ERROR.getMessage();
        }
        return badRequest(message, request);
    }

    /** 请求体无法解析（JSON 格式错误、类型不匹配等） */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Object handleMessageNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("请求体解析失败 uri={}", request.getRequestURI());
        return badRequest("请求体格式不正确", request);
    }

    /** 缺少必填请求参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Object handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return badRequest("缺少必要参数：" + ex.getParameterName(), request);
    }

    /** 请求参数类型不匹配（如页码传了字母） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Object handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return badRequest("参数类型不正确：" + ex.getName(), request);
    }

    /** 请求方法不支持（如对只支持 GET 的地址发起 POST） */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Object handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("请求方式不支持 method={}, uri={}", ex.getMethod(), request.getRequestURI());
        String message = "请求方式不支持：" + ex.getMethod();
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.METHOD_NOT_ALLOWED, message);
        }
        return json(HttpStatus.METHOD_NOT_ALLOWED,
                Result.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), message), request);
    }

    /** 无法生成客户端可接受的响应格式（内容协商失败），不应吞成 500 */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public Object handleNotAcceptable(HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        log.warn("内容协商失败 uri={}", request.getRequestURI());
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.NOT_ACCEPTABLE, "无法接受该响应格式");
        }
        // 此时客户端不接受任何可写格式，只能返回空响应体
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
    }

    /** 上传文件超过限制 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object handleMaxUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        log.warn("上传文件过大：{}", ex.getMessage());
        return badRequest("上传文件过大", request);
    }

    /** 无权限访问（方法级鉴权抛出） */
    @ExceptionHandler(AccessDeniedException.class)
    public Object handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("无权访问 uri={}", request.getRequestURI());
        String message = ResultCode.FORBIDDEN.getMessage();
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.FORBIDDEN, message);
        }
        return json(HttpStatus.FORBIDDEN, Result.fail(ResultCode.FORBIDDEN), request);
    }

    /** 静态资源/路径不存在：交给 404 处理，避免被兜底异常吞成 500 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public Object handleNotFound(Exception ex, HttpServletRequest request) {
        log.warn("资源不存在 uri={}", request.getRequestURI());
        String message = ResultCode.NOT_FOUND.getMessage();
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.NOT_FOUND, message);
        }
        return json(HttpStatus.NOT_FOUND, Result.fail(ResultCode.NOT_FOUND), request);
    }

    /** 兜底异常：打印堆栈，返回 500 */
    @ExceptionHandler(Exception.class)
    public Object handleException(Exception ex, HttpServletRequest request) {
        log.error("系统异常 uri={}", request.getRequestURI(), ex);
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.INTERNAL_SERVER_ERROR, "系统繁忙，请稍后重试");
        }
        return json(HttpStatus.INTERNAL_SERVER_ERROR, Result.fail(ResultCode.BIZ_ERROR), request);
    }

    /** 参数类错误：JSON 与页面两种出口 */
    private Object badRequest(String message, HttpServletRequest request) {
        if (isPageRequest(request)) {
            return newErrorView(HttpStatus.BAD_REQUEST, message);
        }
        return json(HttpStatus.BAD_REQUEST, Result.fail(ResultCode.PARAM_ERROR, message), request);
    }

    /** 接口出口：客户端不接受 JSON 时只返回状态码，避免内容协商失败产生额外异常 */
    private ResponseEntity<Result<Object>> json(HttpStatus status, Result<Object> body, HttpServletRequest request) {
        if (!acceptsJson(request)) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(status).body(body);
    }

    /** 判断客户端是否接受 JSON（浏览器默认带 * / *，也视为可接受） */
    private boolean acceptsJson(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        if (accept == null || accept.isBlank()) {
            return true;
        }
        return accept.contains("application/json") || accept.contains("application/*") || accept.contains("*/*");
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

    /** 业务码 → 错误页：业务码在页面场景按 400 处理，避免出现 200 + 错误页的矛盾 */
    private ModelAndView errorView(Integer code, String message) {
        HttpStatus status = resolveHttpStatus(code);
        if (status.is2xxSuccessful()) {
            status = HttpStatus.BAD_REQUEST;
        }
        return newErrorView(status, message);
    }

    /** 按 HTTP 状态选择错误页模板，并将状态码放入模型供页面展示 */
    private ModelAndView newErrorView(HttpStatus status, String message) {
        String viewName;
        if (status == HttpStatus.NOT_FOUND) {
            viewName = "error/404";
        } else if (status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN) {
            viewName = "error/403";
        } else if (status.is4xxClientError()) {
            viewName = "error/400";
        } else {
            viewName = "error/500";
        }
        ModelAndView modelAndView = new ModelAndView(viewName);
        modelAndView.addObject("message", message);
        modelAndView.addObject("status", status.value());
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
            case 405 -> HttpStatus.METHOD_NOT_ALLOWED;
            case 406 -> HttpStatus.NOT_ACCEPTABLE;
            case 500 -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> code >= 1000 ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}
