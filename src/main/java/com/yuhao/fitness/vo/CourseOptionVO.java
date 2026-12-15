package com.yuhao.fitness.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 课程下拉选项，供后台预约筛选与统计页使用。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseOptionVO {

    private Long id;

    private String name;
}
