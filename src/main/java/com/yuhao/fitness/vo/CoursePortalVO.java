package com.yuhao.fitness.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 前台课程列表/详情展示对象。
 */
@Data
public class CoursePortalVO {

    private Long id;

    private String name;

    /** 教练姓名 */
    private String coachName;

    /** 教练职称/专长，详情页展示 */
    private String coachTitle;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private Integer bookedCount;

    private String image;

    private String intro;

    /** 是否可预约：已上架、未结束且尚有剩余名额 */
    private Boolean available;

    /** 名额文案，形如 8/20 */
    private String capacityText;

    /** 状态文案：可预约 / 已满 / 已结束 */
    private String stateText;
}
