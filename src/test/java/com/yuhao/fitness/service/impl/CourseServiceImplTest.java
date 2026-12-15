package com.yuhao.fitness.service.impl;

import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CourseSaveDTO;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.mapper.CoachMapper;
import com.yuhao.fitness.mapper.CourseMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 课程业务单元测试：不启动 Spring 容器，Mapper 全部使用 Mockito 桩。
 * 重点覆盖新增/编辑的时间与容量校验、上下架校验，以及名额计数的条件更新返回值透传。
 */
@ExtendWith(MockitoExtension.class)
class CourseServiceImplTest {

    @Mock
    private CourseMapper courseMapper;

    @Mock
    private CoachMapper coachMapper;

    @InjectMocks
    private CourseServiceImpl courseService;

    private CourseSaveDTO buildDto() {
        CourseSaveDTO dto = new CourseSaveDTO();
        dto.setName(" 普拉提入门 ");
        dto.setCoachId(1L);
        dto.setStartTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        dto.setEndTime(LocalDateTime.of(2026, 12, 20, 11, 0));
        dto.setCapacity(20);
        dto.setIntro("垫上普拉提基础动作");
        dto.setImage(" /upload/course/pilates.jpg ");
        return dto;
    }

    private Course existingCourse() {
        Course course = new Course();
        course.setId(1L);
        course.setName("瑜伽基础课");
        course.setCoachId(1L);
        course.setStartTime(LocalDateTime.now().plusDays(1));
        course.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));
        course.setCapacity(20);
        course.setBookedCount(3);
        course.setStatus(1);
        return course;
    }

    private Coach coach(Long id, int status) {
        Coach coach = new Coach();
        coach.setId(id);
        coach.setName("王老师");
        coach.setStatus(status);
        return coach;
    }

    // ------------------------------------------------------------------
    // 新增
    // ------------------------------------------------------------------

    @Test
    @DisplayName("新增：默认上架、bookedCount 固定为 0，名称与配图去除首尾空格")
    void saveShouldInsertCourseWithDefaultStatusAndZeroBookedCount() {
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 1));
        when(courseMapper.insert(any(Course.class))).thenReturn(1);

        courseService.save(buildDto());

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).insert(captor.capture());
        Course saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("普拉提入门");
        assertThat(saved.getCoachId()).isEqualTo(1L);
        assertThat(saved.getCapacity()).isEqualTo(20);
        assertThat(saved.getStatus()).isEqualTo(1);
        assertThat(saved.getBookedCount()).isZero();
        assertThat(saved.getImage()).isEqualTo("/upload/course/pilates.jpg");
        assertThat(saved.getIntro()).isEqualTo("垫上普拉提基础动作");
        assertThat(saved.getStartTime()).isEqualTo(buildDto().getStartTime());
        assertThat(saved.getEndTime()).isEqualTo(buildDto().getEndTime());
    }

    @Test
    @DisplayName("新增：表单显式选择下架时按 0 落库")
    void saveShouldRespectExplicitOfflineStatus() {
        CourseSaveDTO dto = buildDto();
        dto.setStatus(0);
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 1));
        when(courseMapper.insert(any(Course.class))).thenReturn(1);

        courseService.save(dto);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).insert(captor.capture());
        assertThat(captor.getValue().getStatus()).isZero();
    }

    @Test
    @DisplayName("新增：结束时间早于开始时间时拒绝，且不落库")
    void saveShouldRejectEndTimeBeforeStartTime() {
        CourseSaveDTO dto = buildDto();
        dto.setEndTime(dto.getStartTime().minusMinutes(30));

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("结束时间必须晚于开始时间");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：结束时间等于开始时间同样拒绝（边界）")
    void saveShouldRejectEndTimeEqualToStartTime() {
        CourseSaveDTO dto = buildDto();
        dto.setEndTime(dto.getStartTime());

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("结束时间必须晚于开始时间");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：开始或结束时间为空时拒绝")
    void saveShouldRejectNullTime() {
        CourseSaveDTO dto = buildDto();
        dto.setStartTime(null);

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("开始时间和结束时间不能为空");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：容量为 0 时拒绝")
    void saveShouldRejectZeroCapacity() {
        CourseSaveDTO dto = buildDto();
        dto.setCapacity(0);

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("课程容量必须大于 0");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：容量为空时拒绝")
    void saveShouldRejectNullCapacity() {
        CourseSaveDTO dto = buildDto();
        dto.setCapacity(null);

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("课程容量必须大于 0");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：教练已离职时拒绝")
    void saveShouldRejectOfflineCoach() {
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 0));

        assertThatThrownBy(() -> courseService.save(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("所选教练不存在或已离职");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：教练不存在时拒绝")
    void saveShouldRejectMissingCoach() {
        when(coachMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> courseService.save(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("所选教练不存在或已离职");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("新增：非法状态值直接拒绝")
    void saveShouldRejectIllegalStatus() {
        CourseSaveDTO dto = buildDto();
        dto.setStatus(2);
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 1));

        assertThatThrownBy(() -> courseService.save(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("课程状态取值不正确");

        verify(courseMapper, never()).insert(any(Course.class));
    }

    // ------------------------------------------------------------------
    // 编辑
    // ------------------------------------------------------------------

    @Test
    @DisplayName("编辑：更新字段但不改状态、不覆盖已预约人数")
    void updateShouldUpdateFieldsWithoutTouchingStatusOrBookedCount() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        CourseSaveDTO dto = buildDto();
        dto.setStatus(0);
        courseService.update(1L, dto);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).updateById(captor.capture());
        Course updated = captor.getValue();
        assertThat(updated.getId()).isEqualTo(1L);
        assertThat(updated.getName()).isEqualTo("普拉提入门");
        assertThat(updated.getCapacity()).isEqualTo(20);
        assertThat(updated.getImage()).isEqualTo("/upload/course/pilates.jpg");
        // 状态统一走 changeStatus；bookedCount 由条件更新维护，编辑时不得写入
        assertThat(updated.getStatus()).isNull();
        assertThat(updated.getBookedCount()).isNull();
        // 教练未变更时不查询教练状态
        verify(coachMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("编辑：容量小于已预约人数时拒绝，且不执行更新")
    void updateShouldRejectCapacityLessThanBookedCount() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());

        CourseSaveDTO dto = buildDto();
        dto.setCapacity(2);

        assertThatThrownBy(() -> courseService.update(1L, dto))
                .isInstanceOf(BizException.class)
                .hasMessage("容量不能小于已预约人数");

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("编辑：容量等于已预约人数时允许（边界）")
    void updateShouldAllowCapacityEqualToBookedCount() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        CourseSaveDTO dto = buildDto();
        dto.setCapacity(3);
        courseService.update(1L, dto);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).updateById(captor.capture());
        assertThat(captor.getValue().getCapacity()).isEqualTo(3);
    }

    @Test
    @DisplayName("编辑：并发预约使数据库容量约束触发时，转换为中文业务异常而非 500")
    void updateShouldTranslateCapacityConstraintViolation() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(courseMapper.updateById(any(Course.class)))
                .thenThrow(new DataIntegrityViolationException("chk_course_booked"));

        CourseSaveDTO dto = buildDto();
        dto.setCapacity(5);

        assertThatThrownBy(() -> courseService.update(1L, dto))
                .isInstanceOf(BizException.class)
                .hasMessage("容量不能小于已预约人数，请刷新后重试")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.PARAM_ERROR.getCode()));
    }

    @Test
    @DisplayName("编辑：课程不存在时抛 NOT_FOUND")
    void updateShouldRejectMissingCourse() {
        when(courseMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> courseService.update(99L, buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("课程不存在")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.NOT_FOUND.getCode()));

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("编辑：更换教练时校验新教练在职")
    void updateShouldRejectOfflineCoachWhenCoachChanged() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(coachMapper.selectById(2L)).thenReturn(coach(2L, 0));

        CourseSaveDTO dto = buildDto();
        dto.setCoachId(2L);

        assertThatThrownBy(() -> courseService.update(1L, dto))
                .isInstanceOf(BizException.class)
                .hasMessage("所选教练不存在或已离职");

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("编辑：保留原教练时不校验其在职状态，已离职教练的课程仍可编辑")
    void updateShouldKeepOriginalCoachEvenIfOffline() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        courseService.update(1L, buildDto());

        verify(coachMapper, never()).selectById(anyLong());
        verify(courseMapper).updateById(any(Course.class));
    }

    @Test
    @DisplayName("编辑：时间倒置时拒绝")
    void updateShouldRejectInvalidTimeRange() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());

        CourseSaveDTO dto = buildDto();
        dto.setEndTime(dto.getStartTime().minusHours(1));

        assertThatThrownBy(() -> courseService.update(1L, dto))
                .isInstanceOf(BizException.class)
                .hasMessage("结束时间必须晚于开始时间");

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    // ------------------------------------------------------------------
    // 上下架
    // ------------------------------------------------------------------

    @Test
    @DisplayName("下架：不校验教练与时间，直接置为下架且不覆盖已预约人数")
    void changeStatusShouldOfflineWithoutCheckingCoach() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        courseService.changeStatus(1L, 0);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getStatus()).isZero();
        assertThat(captor.getValue().getBookedCount()).isNull();
        verify(coachMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("上架：教练在职且课程未结束时置为上架")
    void changeStatusShouldOnlineActiveCoachForUnendedCourse() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 1));
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        courseService.changeStatus(1L, 1);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
        assertThat(captor.getValue().getBookedCount()).isNull();
    }

    @Test
    @DisplayName("上架：授课教练已离职时拒绝")
    void changeStatusShouldRejectOfflineCoachWhenOnline() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 0));

        assertThatThrownBy(() -> courseService.changeStatus(1L, 1))
                .isInstanceOf(BizException.class)
                .hasMessage("授课教练已离职，无法上架该课程");

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("上架：授课教练不存在时拒绝")
    void changeStatusShouldRejectMissingCoachWhenOnline() {
        when(courseMapper.selectById(1L)).thenReturn(existingCourse());
        when(coachMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> courseService.changeStatus(1L, 1))
                .isInstanceOf(BizException.class)
                .hasMessage("授课教练已离职，无法上架该课程");

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("上架：课程已结束时拒绝，返回 COURSE_STARTED 业务码")
    void changeStatusShouldRejectEndedCourse() {
        Course ended = existingCourse();
        ended.setStartTime(LocalDateTime.now().minusHours(2));
        ended.setEndTime(LocalDateTime.now().minusHours(1));
        when(courseMapper.selectById(1L)).thenReturn(ended);
        when(coachMapper.selectById(1L)).thenReturn(coach(1L, 1));

        assertThatThrownBy(() -> courseService.changeStatus(1L, 1))
                .isInstanceOf(BizException.class)
                .hasMessage("课程已结束，无法上架")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.COURSE_STARTED.getCode()));

        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("上下架：非法状态值直接拒绝，不触碰数据库")
    void changeStatusShouldRejectIllegalStatus() {
        assertThatThrownBy(() -> courseService.changeStatus(1L, 3))
                .isInstanceOf(BizException.class)
                .hasMessage("课程状态取值不正确");

        verify(courseMapper, never()).selectById(anyLong());
        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    @DisplayName("上下架：课程不存在时抛 NOT_FOUND")
    void changeStatusShouldRejectMissingCourse() {
        when(courseMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> courseService.changeStatus(99L, 0))
                .isInstanceOf(BizException.class)
                .hasMessage("课程不存在");
    }

    // ------------------------------------------------------------------
    // 名额计数条件更新（SQL 条件见 CourseMapper.xml，这里验证影响行数透传）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("名额 +1：条件更新命中时返回 1")
    void increaseBookedCountShouldReturnAffectedRows() {
        when(courseMapper.increaseBookedCount(1L)).thenReturn(1);

        assertThat(courseService.increaseBookedCount(1L)).isEqualTo(1);
        verify(courseMapper).increaseBookedCount(1L);
    }

    @Test
    @DisplayName("名额 +1：已满或已下架时条件更新返回 0")
    void increaseBookedCountShouldReturnZeroWhenNotAvailable() {
        when(courseMapper.increaseBookedCount(1L)).thenReturn(0);

        assertThat(courseService.increaseBookedCount(1L)).isZero();
        verify(courseMapper).increaseBookedCount(1L);
    }

    @Test
    @DisplayName("名额 -1：条件更新命中时返回 1")
    void decreaseBookedCountShouldReturnAffectedRows() {
        when(courseMapper.decreaseBookedCount(1L)).thenReturn(1);

        assertThat(courseService.decreaseBookedCount(1L)).isEqualTo(1);
        verify(courseMapper).decreaseBookedCount(1L);
    }

    @Test
    @DisplayName("名额 -1：已预约人数为 0 时条件更新返回 0")
    void decreaseBookedCountShouldReturnZeroWhenNoBooked() {
        when(courseMapper.decreaseBookedCount(1L)).thenReturn(0);

        assertThat(courseService.decreaseBookedCount(1L)).isZero();
        verify(courseMapper).decreaseBookedCount(1L);
    }
}
