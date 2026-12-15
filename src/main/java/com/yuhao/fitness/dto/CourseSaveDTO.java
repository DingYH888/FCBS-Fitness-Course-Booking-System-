package com.yuhao.fitness.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 课程新增/编辑表单对象。
 */
@Data
public class CourseSaveDTO {

    @NotBlank(message = "课程名称不能为空")
    @Size(max = 100, message = "课程名称不能超过 100 个字符")
    private String name;

    @NotNull(message = "请选择授课教练")
    private Long coachId;

    @NotNull(message = "请选择开始时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime startTime;

    @NotNull(message = "请选择结束时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime endTime;

    @NotNull(message = "请输入课程容量")
    @Min(value = 1, message = "课程容量必须大于 0")
    private Integer capacity;

    @Size(max = 2000, message = "课程介绍不能超过 2000 个字符")
    private String intro;

    @Size(max = 255, message = "配图路径过长")
    private String image;

    /** 1 上架 / 0 下架，默认上架 */
    private Integer status;
}
