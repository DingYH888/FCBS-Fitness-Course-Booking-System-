package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.ResultCode;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 并发预约集成测试：使用真实数据库验证条件更新乐观锁的防超卖能力。
 * 测试数据全部在专用教练/课程/用户上创建，结束后清理，不影响种子数据。
 */
@SpringBootTest
class ReservationConcurrencyTest {

    private static final int THREADS = 20;
    private static final int CAPACITY = 5;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private CourseMapper courseMapper;

    @Autowired
    private CoachMapper coachMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private ReservationMapper reservationMapper;

    private Long coachId;

    private Long courseId;

    private final List<Long> userIds = new ArrayList<>();

    private final List<Long> extraCourseIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Coach coach = new Coach();
        coach.setName("并发测试教练");
        coach.setGender(1);
        coach.setStatus(1);
        coachMapper.insert(coach);
        coachId = coach.getId();

        courseId = createCourse(CAPACITY);

        for (int i = 0; i < THREADS; i++) {
            SysUser user = new SysUser();
            user.setUsername("cc_" + courseId + "_" + i + "_" + System.nanoTime());
            user.setPassword("x");
            user.setRealName("并发测试用户" + i);
            user.setRole("STUDENT");
            user.setStatus(1);
            sysUserMapper.insert(user);
            userIds.add(user.getId());
        }
    }

    private Long createCourse(int capacity) {
        Course course = new Course();
        course.setName("并发测试课程-" + capacity + "-" + System.nanoTime());
        course.setCoachId(coachId);
        LocalDateTime start = LocalDateTime.now().plusDays(2).withNano(0);
        course.setStartTime(start);
        course.setEndTime(start.plusHours(1));
        course.setCapacity(capacity);
        course.setBookedCount(0);
        course.setStatus(1);
        courseMapper.insert(course);
        return course.getId();
    }

    @AfterEach
    void tearDown() {
        List<Long> allCourses = new ArrayList<>(extraCourseIds);
        if (courseId != null) {
            allCourses.add(courseId);
        }
        allCourses.forEach(id -> {
            reservationMapper.delete(Wrappers.<Reservation>lambdaQuery()
                    .eq(Reservation::getCourseId, id));
            courseMapper.deleteById(id);
        });
        extraCourseIds.clear();
        if (coachId != null) {
            coachMapper.deleteById(coachId);
        }
        userIds.forEach(sysUserMapper::deleteById);
        userIds.clear();
    }

    @Test
    @DisplayName("20 人并发预约容量 5 的课程：仅 5 人成功，booked_count 与有效预约均为 5")
    void concurrentReserveShouldNotOversell() throws Exception {
        ConcurrentResult result = runConcurrentReserve(courseId);

        assertThat(result.unexpected()).isEmpty();
        assertThat(result.success()).isEqualTo(CAPACITY);
        assertThat(result.full()).isEqualTo(THREADS - CAPACITY);

        Course after = courseMapper.selectById(courseId);
        assertThat(after).isNotNull();
        assertThat(after.getBookedCount()).isEqualTo(CAPACITY);

        Long activeCount = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getCourseId, courseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(activeCount).isEqualTo((long) CAPACITY);
    }

    @Test
    @DisplayName("20 线程抢 1 个名额：仅 1 人成功，booked_count 不超过 1")
    void twentyThreadsCompeteForSingleSlotShouldNotOversell() throws Exception {
        Long singleCourseId = createCourse(1);
        extraCourseIds.add(singleCourseId);

        ConcurrentResult result = runConcurrentReserve(singleCourseId);

        assertThat(result.unexpected()).isEmpty();
        assertThat(result.success()).isEqualTo(1);
        assertThat(result.full()).isEqualTo(THREADS - 1);

        Course after = courseMapper.selectById(singleCourseId);
        assertThat(after).isNotNull();
        assertThat(after.getBookedCount()).isEqualTo(1);

        Long activeCount = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getCourseId, singleCourseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(activeCount).isEqualTo(1L);
    }

    @Test
    @DisplayName("20 线程同一用户并发预约同一课程：仅 1 条有效预约，其余全部为重复预约")
    void concurrentSameUserReserveShouldCreateOnlyOneActiveReservation() throws Exception {
        final Long sameUserId = userIds.get(0);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger duplicate = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        try {
            for (int i = 0; i < THREADS; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        reservationService.reserve(sameUserId, courseId);
                        success.incrementAndGet();
                    } catch (BizException ex) {
                        if (Objects.equals(ex.getCode(), ResultCode.DUPLICATE_RESERVATION.getCode())) {
                            duplicate.incrementAndGet();
                        } else {
                            unexpected.add(ex);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    } finally {
                        done.countDown();
                    }
                });
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(done.await(60, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(duplicate.get()).isEqualTo(THREADS - 1);

        // 失败请求的名额 +1 必须随事务回滚，最终只保留 1 个名额
        assertThat(courseMapper.selectById(courseId).getBookedCount()).isEqualTo(1);

        Long totalRows = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, sameUserId)
                .eq(Reservation::getCourseId, courseId));
        Long activeRows = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, sameUserId)
                .eq(Reservation::getCourseId, courseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(totalRows).isEqualTo(1L);
        assertThat(activeRows).isEqualTo(1L);
    }

    private ConcurrentResult runConcurrentReserve(Long targetCourseId) throws Exception {
        List<Long> users = new ArrayList<>(userIds);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger full = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        try {
            for (Long userId : users) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        reservationService.reserve(userId, targetCourseId);
                        success.incrementAndGet();
                    } catch (BizException ex) {
                        if (Objects.equals(ex.getCode(), ResultCode.COURSE_FULL.getCode())) {
                            full.incrementAndGet();
                        } else {
                            unexpected.add(ex);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    } finally {
                        done.countDown();
                    }
                });
            }
            // 所有线程就位后同时放行，尽可能制造并发竞争
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(done.await(60, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }
        return new ConcurrentResult(success.get(), full.get(), unexpected);
    }

    private record ConcurrentResult(int success, int full, List<Throwable> unexpected) {
    }

    @Test
    @DisplayName("同一预约被并发取消两次：只回滚一次名额，NFR-03 保持一致")
    void concurrentCancelShouldOnlyReleaseSlotOnce() throws Exception {
        final Long targetCourseId = courseId;
        final Long userA = userIds.get(0);
        final Long userB = userIds.get(1);
        reservationService.reserve(userA, targetCourseId);
        reservationService.reserve(userB, targetCourseId);
        assertThat(courseMapper.selectById(targetCourseId).getBookedCount()).isEqualTo(2);

        final Reservation target = reservationMapper.selectOne(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getUserId, userA)
                .eq(Reservation::getCourseId, targetCourseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(target).isNotNull();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger notFound = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        try {
            for (int i = 0; i < 2; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        reservationService.cancel(userA, target.getId());
                        success.incrementAndGet();
                    } catch (BizException ex) {
                        if (Objects.equals(ex.getCode(), ResultCode.RESERVATION_NOT_FOUND.getCode())) {
                            notFound.incrementAndGet();
                        } else {
                            unexpected.add(ex);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    } finally {
                        done.countDown();
                    }
                });
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(notFound.get()).isEqualTo(1);
        assertThat(courseMapper.selectById(targetCourseId).getBookedCount()).isEqualTo(1);
        Long activeCount = reservationMapper.selectCount(Wrappers.<Reservation>lambdaQuery()
                .eq(Reservation::getCourseId, targetCourseId)
                .isNotNull(Reservation::getActiveCourseId));
        assertThat(activeCount).isEqualTo(1L);
    }
}
