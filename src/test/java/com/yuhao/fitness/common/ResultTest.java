package com.yuhao.fitness.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Result 统一响应体的构造逻辑测试。
 */
class ResultTest {

    @Test
    @DisplayName("success() 返回 200 与默认提示，数据为空")
    void successWithoutData() {
        Result<Object> result = Result.success();

        assertThat(result.getCode()).isEqualTo(ResultCode.SUCCESS.getCode());
        assertThat(result.getMessage()).isEqualTo("操作成功");
        assertThat(result.getData()).isNull();
    }

    @Test
    @DisplayName("success(data) 携带业务数据")
    void successWithData() {
        Result<List<String>> result = Result.success(List.of("瑜伽基础课"));

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getMessage()).isEqualTo("操作成功");
        assertThat(result.getData()).containsExactly("瑜伽基础课");
    }

    @Test
    @DisplayName("success(message, data) 允许自定义提示且状态码仍为 200")
    void successWithCustomMessage() {
        Result<String> result = Result.success("预约成功", "reservation-1");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getMessage()).isEqualTo("预约成功");
        assertThat(result.getData()).isEqualTo("reservation-1");
    }

    @Test
    @DisplayName("fail(ResultCode) 使用枚举自带的码与提示")
    void failWithResultCode() {
        Result<Object> result = Result.fail(ResultCode.PARAM_ERROR);

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(result.getMessage()).isEqualTo("参数校验失败");
        assertThat(result.getData()).isNull();
    }

    @Test
    @DisplayName("fail(ResultCode, message) 保留枚举码但覆盖提示")
    void failWithResultCodeAndCustomMessage() {
        Result<Object> result = Result.fail(ResultCode.COURSE_FULL, "已满 20 人");

        assertThat(result.getCode()).isEqualTo(1001);
        assertThat(result.getMessage()).isEqualTo("已满 20 人");
        assertThat(result.getData()).isNull();
    }

    @Test
    @DisplayName("fail(code, message) 直接使用传入的数字码")
    void failWithRawCode() {
        Result<Object> result = Result.fail(1006, "预约记录不存在");

        assertThat(result.getCode()).isEqualTo(1006);
        assertThat(result.getMessage()).isEqualTo("预约记录不存在");
    }
}
