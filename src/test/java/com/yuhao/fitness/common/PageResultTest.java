package com.yuhao.fitness.common;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PageResult 分页响应体的转换逻辑测试（基于 MyBatis-Plus 的 Page 实现）。
 */
class PageResultTest {

    @Test
    @DisplayName("of() 应完整复制记录、总数、页码、每页条数与总页数")
    void ofShouldCopyAllFields() {
        Page<String> page = new Page<>(2, 12);
        page.setTotal(25);
        page.setRecords(List.of("瑜伽基础课", "动感单车"));

        PageResult<String> result = PageResult.of(page);

        assertThat(result.getRecords()).containsExactly("瑜伽基础课", "动感单车");
        assertThat(result.getTotal()).isEqualTo(25L);
        assertThat(result.getCurrent()).isEqualTo(2L);
        assertThat(result.getSize()).isEqualTo(12L);
        assertThat(result.getPages()).isEqualTo(3L);
    }

    @Test
    @DisplayName("总数能被每页条数整除时，总页数不额外加一")
    void ofShouldComputePagesWhenTotalDivisible() {
        Page<String> page = new Page<>(1, 12);
        page.setTotal(24);
        page.setRecords(List.of());

        PageResult<String> result = PageResult.of(page);

        assertThat(result.getPages()).isEqualTo(2L);
        assertThat(result.getRecords()).isEmpty();
    }

    @Test
    @DisplayName("空结果集返回总记录 0、总页数 0")
    void ofEmptyPage() {
        Page<String> page = new Page<>(1, 12);

        PageResult<String> result = PageResult.of(page);

        assertThat(result.getTotal()).isZero();
        assertThat(result.getPages()).isZero();
        assertThat(result.getRecords()).isEmpty();
    }

    @Test
    @DisplayName("单条记录时总页数为 1")
    void ofSingleRecord() {
        Page<String> page = new Page<>(1, 12);
        page.setTotal(1);
        page.setRecords(List.of("力量训练"));

        PageResult<String> result = PageResult.of(page);

        assertThat(result.getPages()).isEqualTo(1L);
        assertThat(result.getRecords()).hasSize(1);
    }
}
