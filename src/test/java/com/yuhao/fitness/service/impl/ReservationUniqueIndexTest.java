package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.entity.Reservation;
import com.yuhao.fitness.entity.SysUser;
import com.yuhao.fitness.mapper.CoachMapper;
import com.yuhao.fitness.mapper.CourseMapper;
import com.yuhao.fitness.mapper.ReservationMapper;
import com.yuhao.fitness.mapper.SysUserMapper;
import com.yuhao.fitness.service.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 唯一索引 uk_user_active_course(user_id, active_course_id) 的集成测试：
 * 有效预约不可重复；取消后 active_course_id 置 NULL，可再次预约且保留历史记录。
 */
@SpringBootTest
class ReservationUniqueIndexTest {

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationMapper reservationMapper;

    @Autowired
    private CourseMapper courseMapper;

    @Autowired
    private CoachMapper coachMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    private Long coachId;

    private Long courseId;

    private Long userId;

    @BeforeEach
    void setUp() {
        Coach coach = new Coach();
        coach.setName("唯一索引测试教练");
        coach.setGender(1);
        coach.setStatus(1);
        coachMapper.insert(coach);
        coachId = coach.getId();

        Course course = new Course();
        course.setName("唯一索引测试课程-" + System.nanoTime());
        course.setCoachId(coachId);
        LocalDateTime start = LocalDateTime.now().plusDays(2).withNano(0);
        course.setStartTime(start);
        course.setEndTime(start.plusHours(1));
        course.setCapacity(5);
        course.setBookedCount(0);
        course.setStatus(1);
        courseMapper.insert(course);
        courseId = course.getId();

        SysUser user = new SysUser();
        user.setUsername("uk_test_" + System.nanoTime());
        user.setPassword("x");
        user.setRealName("唯一索引测试学员");
        user.setRole("STUDENT");
        user.setStatus(1);
        sysUserMapper.insert(user);
        userId = user.getId();
    }

    @AfterEach
    void tearDown() {
        if (courseId != null) {
            reservationMapper.delete(Wrappers.<Reservation>lambdaQuery()
                    .eq(Reservation::getCourseId, courseId));
            courseMapper.deleteById(courseId);
        }
        if (coachId != null) {
            coachMapper.deleteById(coachId);
        }
        if (userId != null) {
            sysUserMapper.deleteById(userId);
        }
    }

    @Test
    @DisplayName("唯一索引兜底 → 取消置 NULL → 同一课程可再次预约，历史记录保留")
    void cancelShouldSetActiveNullAndAllowReserveAgain() {
        assertThat(reservationService.reserve(userId, courseId).success()).isTrue();
        assertThat(courseMapper.selectById(courseId).getBookedCount()).isEqualTo(1);

        Reservation active = findActiveReservation();
        assertThat(active).isNotNull();

        // 绕过业务层直接插入相同 user_id + active_course_id，验证唯一索引确实生效
        Reservation duplicate = new Reservation();
        duplicate.setUserId(userId);
        duplicate.setCourseId(courseId);
        duplicate.setActiveCourseId(courseId);
        duplicate.setReserveTime(LocalDateTime.now());
        assertThatThrownBy(() -> reservationMapper.insert(duplicate))
                .isInstanceOf(DuplicateKeyException.class);

        // 业务层重复预约被前校验拦截，不会触发名额 +1
        assertThatThrownBy(() -> reservationService.reserve(userId, courseId))
                .isInstanceOf(BizException.class)
                .hasMessage("您已预约该课程，请勿重复预约");
        assertThat(courseMapper.selectById(courseId).getBookedCount()).isEqualTo(1);

        // 取消：active_course_id 置 NULL、cancel_time 填充、名额回滚
        reservationService.cancel(userId, active.getId());
        Reservation cancelled = reservationMapper.selectById(active.getId());
        assertThat(cancelled.getActiveCourseId()).isNull();
        assertThat(cancelled.getCancelTime()).isNotNull();
        assertThat(courseMapper.selectById(courseId).getBookedCount()).isZero();

        // 取消后可再次预约（唯一索引允许多个 NULL），历史记录保留
        assertThat(reservationService.reserve(userId, courseId).success()).isTrue();
        assertThat(courseMapper.selectById(courseId).getBookedCount()).isEqualTo(1);

        Long totalRows = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getCourseId, courseId));
        Long activeRows = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getCourseId, courseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(totalRows).isEqualTo(2L);
        assertThat(activeRows).isEqualTo(1L);
    }

    private Reservation findActiveReservation() {
        return reservationMapper.selectOne(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getCourseId, courseId)
                .isNotNull(Reservation::getActiveCourseId));
    }
}
