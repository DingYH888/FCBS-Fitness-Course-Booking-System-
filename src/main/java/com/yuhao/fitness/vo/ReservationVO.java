package com.yuhao.fitness.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预约记录展示对象（前台我的预约、后台预约列表共用）。
 */
@Data
public class ReservationVO {

    private Long id;

    private Long courseId;

    private String courseName;

    private String coachName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private LocalDateTime reserveTime;

    private LocalDateTime cancelTime;

    /** 动态推导：已预约 / 已完成 / 已取消 */
    private String stateText;

    /** 是否可取消：有效预约且课程未结束 */
    private Boolean canCancel;

    /** 关联课程是否已下架，用于页面提示徽标 */
    private Boolean courseOfflineFlag;

    /** 学员姓名，仅后台列表使用 */
    private String userRealName;

    /** 有效预约标记，仅供业务层推导状态，页面不展示 */
    private Long activeCourseId;

    /** 课程状态，仅供业务层推导 courseOfflineFlag，页面不展示 */
    private Integer courseStatus;
}
