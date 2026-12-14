package com.yuhao.fitness.common;

/**
 * 业务异常：由 Service 层主动抛出，由 GlobalExceptionHandler 统一转换为响应。
 * 提示信息由父类 RuntimeException 的 message 承载。
 */
public class BizException extends RuntimeException {

    /** 业务状态码，取值见 {@link ResultCode} */
    private final Integer code;

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    public Integer getCode() {
        return code;
    }
}
