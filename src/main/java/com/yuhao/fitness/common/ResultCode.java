package com.yuhao.fitness.common;

import lombok.Getter;

/**
 * 统一响应状态码枚举。
 * 1xxx 为预约相关的业务状态码，前端据此做差异化提示。
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    PARAM_ERROR(400, "参数校验失败"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    BIZ_ERROR(500, "业务处理失败"),

    COURSE_FULL(1001, "该课程名额已满"),
    COURSE_OFFLINE(1002, "课程已下架或不存在"),
    DUPLICATE_RESERVATION(1003, "您已预约该课程，请勿重复预约"),
    TIME_CONFLICT(1004, "该时段与您已预约的课程冲突"),
    COURSE_STARTED(1005, "课程已开始或已结束，无法操作"),
    RESERVATION_NOT_FOUND(1006, "预约记录不存在或不属于当前用户");

    private final Integer code;
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
