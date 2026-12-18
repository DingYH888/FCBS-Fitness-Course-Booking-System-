package com.yuhao.fitness.service;

import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.vo.CourseOptionVO;
import com.yuhao.fitness.vo.ReservationStatVO;
import com.yuhao.fitness.vo.ReservationVO;

import java.util.List;

/**
 * 预约业务接口：学员预约/取消、我的预约、后台预约列表与统计。
 */
public interface ReservationService {

    /**
     * 预约结果：失败场景统一抛业务异常，成功时返回该标记，便于上层统一处理。
     */
    record RetryResult(boolean success, String message) {
        public static RetryResult ok() {
            return new RetryResult(true, "预约成功");
        }
    }

    /** 学员预约课程 */
    RetryResult reserve(Long userId, Long courseId);

    /** 学员取消预约 */
    void cancel(Long userId, Long reservationId);

    /** 我的预约分页，status 为空表示全部 */
    PageResult<ReservationVO> pageMyReservations(Long userId, String status, long current, long size);

    /** 当前用户对指定课程的有效预约，无有效预约时返回 null */
    ReservationVO getMyActiveReservation(Long userId, Long courseId);

    /** 后台全部预约分页，可按课程过滤 */
    PageResult<ReservationVO> pageAll(Long courseId, long current, long size);

    /** 按课程聚合的预约统计，courseId 为空时统计全部课程 */
    List<ReservationStatVO> statistic(Long courseId);

    /** 课程下拉选项 */
    List<CourseOptionVO> listCourseOptions();
}
