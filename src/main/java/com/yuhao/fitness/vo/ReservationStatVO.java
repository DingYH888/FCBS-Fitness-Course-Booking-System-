package com.yuhao.fitness.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程预约统计对象。
 */
@Data
public class ReservationStatVO {

    private Long courseId;

    private String courseName;

    private String coachName;

    private LocalDateTime startTime;

    private Integer capacity;

    /** 有效预约数 */
    private Integer bookedCount;

    /** 剩余名额 */
    private Integer remaining;

    /** 预约率，形如 40% */
    private String rate;
}
