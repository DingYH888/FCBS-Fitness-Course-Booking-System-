package com.yuhao.fitness.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BizException 的码值携带与提示覆盖逻辑测试。
 */
class BizExceptionTest {

    @Test
    @DisplayName("单参构造：使用 ResultCode 的码与默认提示")
    void shouldUseResultCode() {
        BizException ex = new BizException(ResultCode.COURSE_FULL);

        assertThat(ex.getCode()).isEqualTo(1001);
        assertThat(ex.getMessage()).isEqualTo("该课程名额已满");
    }

    @Test
    @DisplayName("双参构造：保留枚举码，提示以自定义内容为准")
    void shouldOverrideMessage() {
        BizException ex = new BizException(ResultCode.TIME_CONFLICT, "与《瑜伽基础课》时间冲突");

        assertThat(ex.getCode()).isEqualTo(1004);
        assertThat(ex.getMessage()).isEqualTo("与《瑜伽基础课》时间冲突");
    }

    @Test
    @DisplayName("属于 RuntimeException，可被统一异常处理器捕获")
    void shouldBeRuntimeException() {
        BizException ex = new BizException(ResultCode.COURSE_OFFLINE);

        assertThat(ex).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("抛出后可被捕获并读取业务码")
    void shouldBeCatchableWithCode() {
        assertThatThrownBy(() -> {
            throw new BizException(ResultCode.DUPLICATE_RESERVATION);
        })
                .isInstanceOf(BizException.class)
                .hasMessage("您已预约该课程，请勿重复预约")
                .satisfies(thrown -> assertThat(((BizException) thrown).getCode()).isEqualTo(1003));
    }
}
