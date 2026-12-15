package com.yuhao.fitness.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台课程列表/详情展示对象。
 */
@Data
public class CourseAdminVO {

    private Long id;

    private String name;

    private Long coachId;

    /** 教练姓名 */
    private String coachName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private Integer bookedCount;

    /** 剩余名额 = capacity - bookedCount */
    private Integer remaining;

    /** 1 上架 / 0 下架 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    private String image;

    private String intro;

    private LocalDateTime createTime;
}
