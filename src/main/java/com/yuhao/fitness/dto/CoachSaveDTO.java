package com.yuhao.fitness.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 教练新增/编辑表单对象。
 */
@Data
public class CoachSaveDTO {

    @NotBlank(message = "教练姓名不能为空")
    @Size(max = 50, message = "教练姓名不能超过 50 个字符")
    private String name;

    /** 1 男 / 2 女 */
    @NotNull(message = "请选择性别")
    @Min(value = 1, message = "性别取值不正确")
    @Max(value = 2, message = "性别取值不正确")
    private Integer gender;

    @Size(max = 50, message = "职称/专长不能超过 50 个字符")
    private String title;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Size(max = 1000, message = "简介不能超过 1000 个字符")
    private String intro;

    @Size(max = 255, message = "头像路径过长")
    private String avatar;

    /** 1 在职 / 0 离职，默认在职 */
    private Integer status;
}
