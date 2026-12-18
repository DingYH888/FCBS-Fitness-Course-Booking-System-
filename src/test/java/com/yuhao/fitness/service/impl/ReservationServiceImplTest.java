package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.entity.Reservation;
import com.yuhao.fitness.mapper.CourseMapper;
import com.yuhao.fitness.mapper.ReservationMapper;
import com.yuhao.fitness.service.ReservationService;
import com.yuhao.fitness.vo.ReservationVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预约业务单元测试：不启动 Spring 容器，Mapper 全部使用 Mockito 桩。
 * 覆盖预约主流程、重复预约、时间冲突、名额已满、取消限制与状态推导。
 */
@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    private static final Long USER_ID = 2L;

    private static final Long COURSE_ID = 1L;

    private static final Long RESERVATION_ID = 100L;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private CourseMapper courseMapper;

    @InjectMocks
    private ReservationServiceImpl reservationService;

    private Course course(int status, LocalDateTime start, LocalDateTime end) {
        Course course = new Course();
        course.setId(COURSE_ID);
        course.setName("瑜伽基础课");
        course.setCoachId(1L);
        course.setStartTime(start);
        course.setEndTime(end);
        course.setCapacity(10);
        course.setBookedCount(3);
        course.setStatus(status);
        return course;
    }

    private Course futureOnlineCourse() {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);
        return course(1, start, start.plusHours(1));
    }

    private Reservation activeReservation(Long userId) {
        Reservation reservation = new Reservation();
        reservation.setId(RESERVATION_ID);
        reservation.setUserId(userId);
        reservation.setCourseId(COURSE_ID);
        reservation.setActiveCourseId(COURSE_ID);
        reservation.setReserveTime(LocalDateTime.now().minusHours(2));
        return reservation;
    }

    // ------------------------------------------------------------------
    // 预约
    // ------------------------------------------------------------------

    @Test
    @DisplayName("正常预约：先条件更新名额，再写入有效预约记录")
    void reserveShouldIncreaseCountThenInsertActiveReservation() {
        Course course = futureOnlineCourse();
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course);
        when(reservationMapper.countActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(0);
        when(reservationMapper.selectConflictList(eq(USER_ID), eq(COURSE_ID), eq(course.getStartTime()), eq(course.getEndTime())))
                .thenReturn(List.of());
        when(courseMapper.increaseBookedCount(COURSE_ID)).thenReturn(1);
        when(reservationMapper.insert(any(Reservation.class))).thenReturn(1);

        ReservationService.RetryResult result = reservationService.reserve(USER_ID, COURSE_ID);

        assertThat(result.success()).isTrue();
        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        InOrder order = inOrder(courseMapper, reservationMapper);
        order.verify(courseMapper).increaseBookedCount(COURSE_ID);
        order.verify(reservationMapper).insert(captor.capture());

        Reservation saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getCourseId()).isEqualTo(COURSE_ID);
        assertThat(saved.getActiveCourseId()).isEqualTo(COURSE_ID);
        assertThat(saved.getReserveTime()).isNotNull();
        assertThat(saved.getCancelTime()).isNull();
    }

    @Test
    @DisplayName("预约已下架课程：抛 COURSE_OFFLINE，不占用名额")
    void reserveShouldRejectOfflineCourse() {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(0, LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(1).plusHours(1)));

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .hasMessage("课程已下架或不存在")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_OFFLINE.getCode()));

        verify(courseMapper, never()).increaseBookedCount(any());
        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    @DisplayName("预约已结束课程：抛 COURSE_STARTED，不占用名额")
    void reserveShouldRejectEndedCourse() {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(1, LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusHours(1)));

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_STARTED.getCode()));

        verify(courseMapper, never()).increaseBookedCount(any());
    }

    @Test
    @DisplayName("重复预约：已有有效预约时抛 DUPLICATE_RESERVATION")
    void reserveShouldRejectDuplicateReservation() {
        when(courseMapper.selectById(COURSE_ID)).thenReturn(futureOnlineCourse());
        when(reservationMapper.countActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(1);

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .hasMessage("您已预约该课程，请勿重复预约")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.DUPLICATE_RESERVATION.getCode()));

        verify(courseMapper, never()).increaseBookedCount(any());
    }

    @Test
    @DisplayName("时间冲突：提示信息带上冲突课程名，且不占用名额")
    void reserveShouldRejectTimeConflictWithCourseName() {
        Course course = futureOnlineCourse();
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course);
        when(reservationMapper.countActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(0);
        when(reservationMapper.selectConflictList(eq(USER_ID), eq(COURSE_ID), eq(course.getStartTime()), eq(course.getEndTime())))
                .thenReturn(List.of("力量训练"));

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .hasMessage("该时段与已预约课程「力量训练」冲突")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.TIME_CONFLICT.getCode()));

        verify(courseMapper, never()).increaseBookedCount(any());
    }

    @Test
    @DisplayName("名额已满：条件更新影响行数为 0 时抛 COURSE_FULL，且不写预约记录")
    void reserveShouldRejectWhenCourseFull() {
        Course course = futureOnlineCourse();
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course);
        when(reservationMapper.countActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(0);
        when(reservationMapper.selectConflictList(eq(USER_ID), eq(COURSE_ID), eq(course.getStartTime()), eq(course.getEndTime())))
                .thenReturn(List.of());
        when(courseMapper.increaseBookedCount(COURSE_ID)).thenReturn(0);

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .hasMessage("该课程名额已满")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_FULL.getCode()));

        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    @DisplayName("并发唯一索引兜底：插入冲突转为 DUPLICATE_RESERVATION")
    void reserveShouldTranslateDuplicateKeyException() {
        Course course = futureOnlineCourse();
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course);
        when(reservationMapper.countActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(0);
        when(reservationMapper.selectConflictList(eq(USER_ID), eq(COURSE_ID), eq(course.getStartTime()), eq(course.getEndTime())))
                .thenReturn(List.of());
        when(courseMapper.increaseBookedCount(COURSE_ID)).thenReturn(1);
        when(reservationMapper.insert(any(Reservation.class)))
                .thenThrow(new DuplicateKeyException("uk_user_active_course"));

        assertThatThrownBy(() -> reservationService.reserve(USER_ID, COURSE_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.DUPLICATE_RESERVATION.getCode()));
    }

    // ------------------------------------------------------------------
    // 取消
    // ------------------------------------------------------------------

    @Test
    @DisplayName("正常取消：条件更新成功后名额 -1，取消动作只执行一次")
    void cancelShouldReleaseSlotAndKeepHistory() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(USER_ID));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(futureOnlineCourse());
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        reservationService.cancel(USER_ID, RESERVATION_ID);

        verify(reservationMapper).update(isNull(), any());
        verify(courseMapper).decreaseBookedCount(COURSE_ID);
    }

    @Test
    @DisplayName("课程已下架但未结束：仍然允许取消（BR-19）")
    void cancelShouldAllowOfflineButUnendedCourse() {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(USER_ID));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(0, start, start.plusHours(1)));
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        reservationService.cancel(USER_ID, RESERVATION_ID);

        verify(reservationMapper).update(isNull(), any());
        verify(courseMapper).decreaseBookedCount(COURSE_ID);
    }

    @Test
    @DisplayName("并发取消同一预约：条件更新影响 0 行时不再回滚名额")
    void cancelShouldNotDecreaseWhenConditionalUpdateMisses() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(USER_ID));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(futureOnlineCourse());
        when(reservationMapper.update(isNull(), any())).thenReturn(0);

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.RESERVATION_NOT_FOUND.getCode()));

        verify(courseMapper, never()).decreaseBookedCount(any());
    }

    @Test
    @DisplayName("课程已结束：禁止取消，不回收名额也不更新记录")
    void cancelShouldRejectEndedCourse() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(USER_ID));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(1, LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusHours(1)));

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_STARTED.getCode()));

        verify(courseMapper, never()).decreaseBookedCount(any());
        verify(reservationMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("课程已开始但未结束：同样禁止取消（BR-08）")
    void cancelShouldRejectStartedCourse() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(USER_ID));
        when(courseMapper.selectById(COURSE_ID)).thenReturn(course(1,
                LocalDateTime.now().minusMinutes(30), LocalDateTime.now().plusMinutes(30)));

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_STARTED.getCode()));

        verify(courseMapper, never()).decreaseBookedCount(any());
        verify(reservationMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("取消他人预约：抛 RESERVATION_NOT_FOUND")
    void cancelShouldRejectOtherUsersReservation() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(activeReservation(99L));

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .hasMessage("预约记录不存在或不属于当前用户")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.RESERVATION_NOT_FOUND.getCode()));

        verify(courseMapper, never()).decreaseBookedCount(any());
    }

    @Test
    @DisplayName("重复取消：active_course_id 已为 NULL 时抛 RESERVATION_NOT_FOUND")
    void cancelShouldRejectAlreadyCancelledReservation() {
        Reservation cancelled = activeReservation(USER_ID);
        cancelled.setActiveCourseId(null);
        cancelled.setCancelTime(LocalDateTime.now().minusMinutes(10));
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(cancelled);

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.RESERVATION_NOT_FOUND.getCode()));

        verify(courseMapper, never()).decreaseBookedCount(any());
    }

    @Test
    @DisplayName("取消不存在的记录：抛 RESERVATION_NOT_FOUND")
    void cancelShouldRejectMissingReservation() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(null);

        assertThatThrownBy(() -> reservationService.cancel(USER_ID, RESERVATION_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.RESERVATION_NOT_FOUND.getCode()));
    }

    // ------------------------------------------------------------------
    // 状态推导
    // ------------------------------------------------------------------

    @Test
    @DisplayName("我的预约：状态、可取消标记与下架标记全部由业务层动态推导")
    void pageMyReservationsShouldDeriveStateTextAndFlags() {
        LocalDateTime now = LocalDateTime.now();

        ReservationVO future = new ReservationVO();
        future.setId(1L);
        future.setActiveCourseId(COURSE_ID);
        future.setStartTime(now.plusDays(1));
        future.setEndTime(now.plusDays(1).plusHours(1));
        future.setCourseStatus(1);

        ReservationVO completed = new ReservationVO();
        completed.setId(2L);
        completed.setActiveCourseId(COURSE_ID);
        completed.setStartTime(now.minusHours(2));
        completed.setEndTime(now.minusHours(1));
        completed.setCourseStatus(1);

        ReservationVO cancelled = new ReservationVO();
        cancelled.setId(3L);
        cancelled.setActiveCourseId(null);
        cancelled.setStartTime(now.plusDays(1));
        cancelled.setEndTime(now.plusDays(1).plusHours(1));
        cancelled.setCourseStatus(0);

        ReservationVO started = new ReservationVO();
        started.setId(4L);
        started.setActiveCourseId(COURSE_ID);
        started.setStartTime(now.minusMinutes(10));
        started.setEndTime(now.plusMinutes(50));
        started.setCourseStatus(1);

        Page<ReservationVO> page = new Page<>(1, 10);
        page.setRecords(List.of(future, completed, cancelled, started));
        page.setTotal(4);
        when(reservationMapper.selectMyPage(any(), eq(USER_ID), isNull())).thenReturn(page);

        PageResult<ReservationVO> result = reservationService.pageMyReservations(USER_ID, null, 1, 10);

        assertThat(result.getTotal()).isEqualTo(4);
        assertThat(future.getStateText()).isEqualTo("已预约");
        assertThat(future.getCanCancel()).isTrue();
        assertThat(future.getCourseOfflineFlag()).isFalse();

        assertThat(completed.getStateText()).isEqualTo("已完成");
        assertThat(completed.getCanCancel()).isFalse();

        // 已开始但未结束：状态仍是已预约，但不允许取消
        assertThat(started.getStateText()).isEqualTo("已预约");
        assertThat(started.getCanCancel()).isFalse();

        assertThat(cancelled.getStateText()).isEqualTo("已取消");
        assertThat(cancelled.getCanCancel()).isFalse();
        assertThat(cancelled.getCourseOfflineFlag()).isTrue();
    }

    @Test
    @DisplayName("我的预约：筛选值只透传合法枚举，非法值按全部处理")
    void pageMyReservationsShouldNormalizeStatus() {
        Page<ReservationVO> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0);
        when(reservationMapper.selectMyPage(any(), eq(USER_ID), eq("cancelled"))).thenReturn(page);
        when(reservationMapper.selectMyPage(any(), eq(USER_ID), isNull())).thenReturn(page);

        reservationService.pageMyReservations(USER_ID, "cancelled", 1, 10);
        verify(reservationMapper).selectMyPage(any(), eq(USER_ID), eq("cancelled"));

        reservationService.pageMyReservations(USER_ID, "unknown", 1, 10);
        verify(reservationMapper).selectMyPage(any(), eq(USER_ID), isNull());
    }

    @Test
    @DisplayName("课程详情：查询当前用户有效预约并推导可取消状态")
    void getMyActiveReservationShouldFillDerivedFields() {
        LocalDateTime now = LocalDateTime.now();
        ReservationVO vo = new ReservationVO();
        vo.setId(9L);
        vo.setActiveCourseId(COURSE_ID);
        vo.setStartTime(now.plusHours(1));
        vo.setEndTime(now.plusHours(2));
        vo.setCourseStatus(1);
        when(reservationMapper.selectMyActiveByUserAndCourse(USER_ID, COURSE_ID)).thenReturn(vo);

        ReservationVO result = reservationService.getMyActiveReservation(USER_ID, COURSE_ID);

        assertThat(result.getStateText()).isEqualTo("已预约");
        assertThat(result.getCanCancel()).isTrue();
        assertThat(result.getCourseOfflineFlag()).isFalse();
    }
}
