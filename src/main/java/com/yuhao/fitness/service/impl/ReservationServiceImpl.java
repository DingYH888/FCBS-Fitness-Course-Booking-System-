package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.entity.Reservation;
import com.yuhao.fitness.mapper.CourseMapper;
import com.yuhao.fitness.mapper.ReservationMapper;
import com.yuhao.fitness.service.ReservationService;
import com.yuhao.fitness.vo.CourseOptionVO;
import com.yuhao.fitness.vo.ReservationStatVO;
import com.yuhao.fitness.vo.ReservationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 预约业务实现。
 * <p>
 * 并发防护分三层：
 * 1) 名额防超卖：复用 CourseMapper.increaseBookedCount 的条件更新乐观锁，
 *    UPDATE ... WHERE id = ? AND status = 1 AND booked_count &lt; capacity，
 *    影响行数为 0 即视为名额已满，不做“先查再改”；
 * 2) 防重复预约：数据库唯一索引 uk_user_active_course(user_id, active_course_id)
 *    作为最终兜底，捕获 DuplicateKeyException 转为业务提示；
 * 3) 事务一致性：预约（名额 +1 与插入记录）和取消（名额 -1 与更新记录）
 *    各自在一个事务内完成，任一步失败整体回滚，保证 booked_count 与 reservation 一致。
 * 4) 取消幂等：取消时先做条件更新（仅 active_course_id 非空才置 NULL），
 *    并发重复取消只有一个请求能更新成功并回滚名额，避免同一预约被重复扣减。
 * <p>
 * 不使用 synchronized 与 SELECT ... FOR UPDATE。
 */
@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private static final int COURSE_STATUS_ON = 1;

    private final ReservationMapper reservationMapper;
    private final CourseMapper courseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RetryResult reserve(Long userId, Long courseId) {
        // ① 课程必须存在且已上架
        Course course = courseMapper.selectById(courseId);
        if (course == null || course.getStatus() == null || course.getStatus() != COURSE_STATUS_ON) {
            throw new BizException(ResultCode.COURSE_OFFLINE);
        }
        LocalDateTime now = LocalDateTime.now();
        // ② 课程必须未结束
        if (!course.getEndTime().isAfter(now)) {
            throw new BizException(ResultCode.COURSE_STARTED);
        }
        // ③ 同一用户对同一课程只允许一条有效预约
        if (reservationMapper.countActiveByUserAndCourse(userId, courseId) > 0) {
            throw new BizException(ResultCode.DUPLICATE_RESERVATION);
        }
        // ④ 时间冲突：targetStart < existEnd AND existStart < targetEnd
        //    排除目标课程本身，同一课程的重复由 ③ 与唯一索引负责；
        //    已知限制：同一用户并发提交两门时间重叠的课程时，两个请求可能同时通过本校验。
        //    现有约束禁止 FOR UPDATE / synchronized，不额外引入用户级锁，接受该极小概率窗口。
        List<String> conflicts = reservationMapper.selectConflictList(
                userId, courseId, course.getStartTime(), course.getEndTime());
        if (!conflicts.isEmpty()) {
            throw new BizException(ResultCode.TIME_CONFLICT,
                    "该时段与已预约课程「" + String.join("、", conflicts) + "」冲突");
        }
        // ⑤ 条件更新扣减名额，影响行数为 0 说明已满或已下架
        int affected = courseMapper.increaseBookedCount(courseId);
        if (affected == 0) {
            throw new BizException(ResultCode.COURSE_FULL);
        }
        // ⑥ 写入预约记录
        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setCourseId(courseId);
        reservation.setActiveCourseId(courseId);
        reservation.setReserveTime(now);
        try {
            reservationMapper.insert(reservation);
        } catch (DuplicateKeyException ex) {
            // ⑦ 并发下唯一索引兜底，事务回滚会同时撤销上面的名额 +1
            throw new BizException(ResultCode.DUPLICATE_RESERVATION);
        }
        return RetryResult.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long userId, Long reservationId) {
        // ① 记录必须存在且属于当前用户
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null || !Objects.equals(userId, reservation.getUserId())) {
            throw new BizException(ResultCode.RESERVATION_NOT_FOUND);
        }
        // ② 已取消的记录不能重复取消
        if (reservation.getActiveCourseId() == null) {
            throw new BizException(ResultCode.RESERVATION_NOT_FOUND);
        }
        Course course = courseMapper.selectById(reservation.getCourseId());
        if (course == null) {
            throw new BizException(ResultCode.RESERVATION_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        // ③ BR-08：已开始或已结束的课程禁止取消，与上下架状态无关
        if (!course.getStartTime().isAfter(now)) {
            throw new BizException(ResultCode.COURSE_STARTED);
        }
        // ④ 条件更新作为取消闸门：仅当记录仍有效时才置 NULL 并填充取消时间，
        //    并发重复取消时只有一个请求影响 1 行，避免同一预约被重复回滚名额
        int affected = reservationMapper.update(null,
                Wrappers.<Reservation>lambdaUpdate()
                        .eq(Reservation::getId, reservationId)
                        .eq(Reservation::getUserId, userId)
                        .isNotNull(Reservation::getActiveCourseId)
                        .set(Reservation::getActiveCourseId, null)
                        .set(Reservation::getCancelTime, now));
        if (affected == 0) {
            // 并发下已被其他请求取消
            throw new BizException(ResultCode.RESERVATION_NOT_FOUND);
        }
        // ⑤ 名额回滚，条件更新保证不会减成负数
        courseMapper.decreaseBookedCount(reservation.getCourseId());
    }

    @Override
    public PageResult<ReservationVO> pageMyReservations(Long userId, String status, long current, long size) {
        Page<ReservationVO> page = new Page<>(Math.max(current, 1), Math.max(size, 1));
        IPage<ReservationVO> result = reservationMapper.selectMyPage(page, userId, normalizeStatus(status));
        result.getRecords().forEach(this::fillDerivedFields);
        return PageResult.of(result);
    }

    @Override
    public ReservationVO getMyActiveReservation(Long userId, Long courseId) {
        ReservationVO vo = reservationMapper.selectMyActiveByUserAndCourse(userId, courseId);
        if (vo != null) {
            fillDerivedFields(vo);
        }
        return vo;
    }

    @Override
    public PageResult<ReservationVO> pageAll(Long courseId, long current, long size) {
        Page<ReservationVO> page = new Page<>(Math.max(current, 1), Math.max(size, 1));
        IPage<ReservationVO> result = reservationMapper.selectAllPage(page, courseId);
        result.getRecords().forEach(this::fillDerivedFields);
        return PageResult.of(result);
    }

    @Override
    public List<ReservationStatVO> statistic(Long courseId) {
        return reservationMapper.selectStatistic(courseId);
    }

    @Override
    public List<CourseOptionVO> listCourseOptions() {
        return reservationMapper.selectCourseOptions();
    }

    /** 只接受三种合法筛选值，其余（含 null、空串、未知值）一律按“全部”处理 */
    private String normalizeStatus(String status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case "reserved", "completed", "cancelled" -> status;
            default -> null;
        };
    }

    /**
     * 状态全部动态推导，不读取数据库中的状态字段。
     */    private void fillDerivedFields(ReservationVO vo) {
        LocalDateTime now = LocalDateTime.now();
        boolean active = vo.getActiveCourseId() != null;
        if (!active) {
            vo.setStateText("已取消");
            vo.setCanCancel(false);
        } else if (vo.getEndTime() != null && vo.getEndTime().isBefore(now)) {
            vo.setStateText("已完成");
            vo.setCanCancel(false);
        } else {
            vo.setStateText("已预约");
            // 与取消规则保持一致：课程一旦开始就不再允许取消
            vo.setCanCancel(vo.getStartTime() != null && vo.getStartTime().isAfter(now));
        }
        vo.setCourseOfflineFlag(vo.getCourseStatus() != null && vo.getCourseStatus() == 0);
    }
}
