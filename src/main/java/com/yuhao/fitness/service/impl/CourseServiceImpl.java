package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CourseSaveDTO;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.mapper.CoachMapper;
import com.yuhao.fitness.mapper.CourseMapper;
import com.yuhao.fitness.service.CourseService;
import com.yuhao.fitness.vo.CourseAdminVO;
import com.yuhao.fitness.vo.CoursePortalVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 课程业务实现。
 */
@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 0;
    private static final int BOOKED_COUNT_OF_NEW_COURSE = 0;

    private final CourseMapper courseMapper;
    private final CoachMapper coachMapper;

    @Override
    public PageResult<CourseAdminVO> pageAdmin(String keyword, Integer status, Long coachId,
                                               long current, long size) {
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        Page<CourseAdminVO> page = new Page<>(Math.max(current, 1), Math.max(size, 1));
        IPage<CourseAdminVO> result = courseMapper.selectAdminPage(page, kw, status, coachId);
        return PageResult.of(result);
    }

    @Override
    public CourseAdminVO getAdminById(Long id) {
        CourseAdminVO vo = courseMapper.selectAdminById(id);
        if (vo == null) {
            throw new BizException(ResultCode.NOT_FOUND, "课程不存在");
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(CourseSaveDTO dto) {
        validateTimeRange(dto);
        validateCapacity(dto.getCapacity());
        validateCoach(dto.getCoachId());
        int status = dto.getStatus() == null ? STATUS_ON : dto.getStatus();
        if (status != STATUS_ON && status != STATUS_OFF) {
            throw new BizException(ResultCode.PARAM_ERROR, "课程状态取值不正确");
        }
        Course course = new Course();
        copyFields(dto, course);
        course.setStatus(status);
        // 新增课程名额固定从 0 开始，不接受表单传入
        course.setBookedCount(BOOKED_COUNT_OF_NEW_COURSE);
        courseMapper.insert(course);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CourseSaveDTO dto) {
        Course existing = requireCourse(id);
        validateTimeRange(dto);
        validateCapacity(dto.getCapacity());
        if (dto.getCapacity() < existing.getBookedCount()) {
            throw new BizException(ResultCode.PARAM_ERROR, "容量不能小于已预约人数");
        }
        // 仅当换教练时校验新教练在职，保留原教练（可能已离职）的课程仍可编辑
        if (!Objects.equals(dto.getCoachId(), existing.getCoachId())) {
            validateCoach(dto.getCoachId());
        }
        Course course = new Course();
        course.setId(id);
        copyFields(dto, course);
        // 编辑不改状态：上架需校验教练在职与课程未结束，统一走 changeStatus
        try {
            courseMapper.updateById(course);
        } catch (DataIntegrityViolationException ex) {
            // 并发预约可能让 booked_count 在“查询-校验-更新”之间超过新容量，此时由数据库 CHECK 兜底
            throw new BizException(ResultCode.PARAM_ERROR, "容量不能小于已预约人数，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != STATUS_ON && status != STATUS_OFF)) {
            throw new BizException(ResultCode.PARAM_ERROR, "课程状态取值不正确");
        }
        Course course = requireCourse(id);
        if (status == STATUS_ON) {
            Coach coach = coachMapper.selectById(course.getCoachId());
            if (coach == null || coach.getStatus() == null || coach.getStatus() != STATUS_ON) {
                throw new BizException(ResultCode.PARAM_ERROR, "授课教练已离职，无法上架该课程");
            }
            if (!course.getEndTime().isAfter(LocalDateTime.now())) {
                throw new BizException(ResultCode.COURSE_STARTED, "课程已结束，无法上架");
            }
        }
        // 只更新状态：bookedCount 置空后不会进入 SET，避免用旧值覆盖并发变化的名额；
        // 其余字段沿用数据库现值，防止 ALWAYS 策略把 intro/image 写回 NULL
        course.setBookedCount(null);
        course.setStatus(status);
        courseMapper.updateById(course);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireCourse(id);
        if (courseMapper.countActiveReservationByCourseId(id) > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该课程已有预约记录，无法删除");
        }
        courseMapper.deleteById(id);
    }

    @Override
    public PageResult<CoursePortalVO> pagePortal(String keyword, long current, long size) {
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        Page<CoursePortalVO> page = new Page<>(Math.max(current, 1), Math.max(size, 1));
        IPage<CoursePortalVO> result = courseMapper.selectPortalPage(page, kw);
        return PageResult.of(result);
    }

    @Override
    public CoursePortalVO getPortalById(Long id) {
        // SQL 已限定 status = 1 且 end_time > NOW()，查不到即视为不可访问
        CoursePortalVO vo = courseMapper.selectPortalDetail(id);
        if (vo == null) {
            throw new BizException(ResultCode.COURSE_OFFLINE);
        }
        return vo;
    }

    @Override
    public int increaseBookedCount(Long courseId) {
        return courseMapper.increaseBookedCount(courseId);
    }

    @Override
    public int decreaseBookedCount(Long courseId) {
        return courseMapper.decreaseBookedCount(courseId);
    }

    private Course requireCourse(Long id) {
        Course course = courseMapper.selectById(id);
        if (course == null) {
            throw new BizException(ResultCode.NOT_FOUND, "课程不存在");
        }
        return course;
    }

    private void validateTimeRange(CourseSaveDTO dto) {
        if (dto.getStartTime() == null || dto.getEndTime() == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "开始时间和结束时间不能为空");
        }
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
    }

    private void validateCapacity(Integer capacity) {
        if (capacity == null || capacity < 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "课程容量必须大于 0");
        }
    }

    private void validateCoach(Long coachId) {
        Coach coach = coachId == null ? null : coachMapper.selectById(coachId);
        if (coach == null || coach.getStatus() == null || coach.getStatus() != STATUS_ON) {
            throw new BizException(ResultCode.PARAM_ERROR, "所选教练不存在或已离职");
        }
    }

    private void copyFields(CourseSaveDTO dto, Course course) {
        course.setName(dto.getName().trim());
        course.setCoachId(dto.getCoachId());
        course.setStartTime(dto.getStartTime());
        course.setEndTime(dto.getEndTime());
        course.setCapacity(dto.getCapacity());
        course.setIntro(dto.getIntro());
        course.setImage(StringUtils.hasText(dto.getImage()) ? dto.getImage().trim() : null);
    }
}
