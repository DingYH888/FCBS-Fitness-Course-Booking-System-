package com.yuhao.fitness.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 教练下拉框选项，仅含在职教练。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CoachOptionVO {

    private Long id;

    private String name;
}
