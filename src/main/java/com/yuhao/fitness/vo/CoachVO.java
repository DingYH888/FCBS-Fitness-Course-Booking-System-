package com.yuhao.fitness.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教练列表/详情展示对象。
 */
@Data
public class CoachVO {

    private Long id;

    private String name;

    /** 1 男 / 2 女 */
    private Integer gender;

    /** 性别文案 */
    private String genderText;

    private String title;

    private String phone;

    private String intro;

    private String avatar;

    /** 1 在职 / 0 离职 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    private LocalDateTime createTime;

    /** 名下已上架课程数量，用于停用前的风险提示 */
    private Integer onSaleCourseCount;
}
