package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CoachSaveDTO;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.mapper.CoachMapper;
import com.yuhao.fitness.vo.CoachOptionVO;
import com.yuhao.fitness.vo.CoachVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 教练业务单元测试：不启动 Spring 容器，Mapper 全部使用 Mockito 桩。
 * 重点是停用教练时同步下架名下已上架课程的业务逻辑。
 */
@ExtendWith(MockitoExtension.class)
class CoachServiceImplTest {

    @Mock
    private CoachMapper coachMapper;

    @InjectMocks
    private CoachServiceImpl coachService;

    private CoachSaveDTO buildDto() {
        CoachSaveDTO dto = new CoachSaveDTO();
        dto.setName(" 赵教练 ");
        dto.setGender(1);
        dto.setTitle("力量训练教练");
        dto.setPhone("13900001111");
        dto.setIntro("从业 5 年");
        return dto;
    }

    private Coach existingCoach() {
        Coach coach = new Coach();
        coach.setId(1L);
        coach.setName("王老师");
        coach.setGender(2);
        coach.setStatus(1);
        return coach;
    }

    @Test
    @DisplayName("新增：默认在职，姓名去除首尾空格，字段完整落库")
    void saveShouldInsertCoachWithDefaultStatus() {
        when(coachMapper.insert(any(Coach.class))).thenReturn(1);

        coachService.save(buildDto());

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).insert(captor.capture());
        Coach saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("赵教练");
        assertThat(saved.getStatus()).isEqualTo(1);
        assertThat(saved.getGender()).isEqualTo(1);
        assertThat(saved.getTitle()).isEqualTo("力量训练教练");
        assertThat(saved.getPhone()).isEqualTo("13900001111");
        assertThat(saved.getIntro()).isEqualTo("从业 5 年");
    }

    @Test
    @DisplayName("新增：显式指定离职状态时按表单值落库")
    void saveShouldRespectExplicitStatus() {
        CoachSaveDTO dto = buildDto();
        dto.setStatus(0);
        when(coachMapper.insert(any(Coach.class))).thenReturn(1);

        coachService.save(dto);

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).insert(captor.capture());
        assertThat(captor.getValue().getStatus()).isZero();
    }

    @Test
    @DisplayName("编辑：字段更新成功，未传状态时保留原状态")
    void updateShouldKeepStatusWhenNull() {
        Coach coach = existingCoach();
        when(coachMapper.selectById(1L)).thenReturn(coach);
        when(coachMapper.updateById(any(Coach.class))).thenReturn(1);

        CoachSaveDTO dto = buildDto();
        dto.setStatus(null);
        coachService.update(1L, dto);

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
        assertThat(captor.getValue().getName()).isEqualTo("赵教练");
    }

    @Test
    @DisplayName("编辑：忽略表单里的状态，必须走 changeStatus 才能启停（防绕过同步下架规则）")
    void updateShouldIgnoreStatusChange() {
        Coach coach = existingCoach();
        when(coachMapper.selectById(1L)).thenReturn(coach);
        when(coachMapper.updateById(any(Coach.class))).thenReturn(1);

        CoachSaveDTO dto = buildDto();
        dto.setStatus(0);
        coachService.update(1L, dto);

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
        verify(coachMapper, never()).offlineCourseByCoachId(anyLong());
    }

    @Test
    @DisplayName("编辑：教练不存在时抛 NOT_FOUND，且不执行更新")
    void updateShouldRejectMissingCoach() {
        when(coachMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> coachService.update(99L, buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("教练不存在")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.NOT_FOUND.getCode()));

        verify(coachMapper, never()).updateById(any(Coach.class));
    }

    @Test
    @DisplayName("停用：名下有在架课程时先批量下架，再置教练为离职，并返回下架数量")
    void changeStatusShouldOfflineCoursesBeforeDisablingCoach() {
        Coach coach = existingCoach();
        when(coachMapper.selectById(1L)).thenReturn(coach);
        when(coachMapper.selectOnSaleCourseByCoachId(1L))
                .thenReturn(List.of("瑜伽基础课", "晨间流瑜伽"));
        when(coachMapper.offlineCourseByCoachId(1L)).thenReturn(2);
        when(coachMapper.updateById(any(Coach.class))).thenReturn(1);

        int offlined = coachService.changeStatus(1L, 0);

        assertThat(offlined).isEqualTo(2);
        InOrder order = inOrder(coachMapper);
        order.verify(coachMapper).selectOnSaleCourseByCoachId(1L);
        order.verify(coachMapper).offlineCourseByCoachId(1L);
        order.verify(coachMapper).updateById(any(Coach.class));

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isZero();
    }

    @Test
    @DisplayName("停用：名下无在架课程时不触发批量下架，返回 0")
    void changeStatusShouldSkipOfflineWhenNoOnSaleCourse() {
        when(coachMapper.selectById(1L)).thenReturn(existingCoach());
        when(coachMapper.selectOnSaleCourseByCoachId(1L)).thenReturn(List.of());
        when(coachMapper.updateById(any(Coach.class))).thenReturn(1);

        int offlined = coachService.changeStatus(1L, 0);

        assertThat(offlined).isZero();
        verify(coachMapper, never()).offlineCourseByCoachId(anyLong());
    }

    @Test
    @DisplayName("启用：不查询/不影响课程，直接把状态置为在职")
    void changeStatusEnabledShouldNotTouchCourses() {
        when(coachMapper.selectById(1L)).thenReturn(existingCoach());
        when(coachMapper.updateById(any(Coach.class))).thenReturn(1);

        int offlined = coachService.changeStatus(1L, 1);

        assertThat(offlined).isZero();
        verify(coachMapper, never()).selectOnSaleCourseByCoachId(anyLong());
        verify(coachMapper, never()).offlineCourseByCoachId(anyLong());

        ArgumentCaptor<Coach> captor = ArgumentCaptor.forClass(Coach.class);
        verify(coachMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
    }

    @Test
    @DisplayName("启停：非法状态值直接拒绝，不触碰数据库")
    void changeStatusShouldRejectIllegalStatus() {
        assertThatThrownBy(() -> coachService.changeStatus(1L, 3))
                .isInstanceOf(BizException.class)
                .hasMessage("教练状态取值不正确");

        verify(coachMapper, never()).selectById(anyLong());
        verify(coachMapper, never()).updateById(any(Coach.class));
    }

    @Test
    @DisplayName("启停：教练不存在时抛 NOT_FOUND")
    void changeStatusShouldRejectMissingCoach() {
        when(coachMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> coachService.changeStatus(99L, 0))
                .isInstanceOf(BizException.class)
                .hasMessage("教练不存在");
    }

    @Test
    @DisplayName("删除：名下有课程时拦截并给出中文提示，不执行删除")
    void deleteShouldRejectCoachWithCourses() {
        when(coachMapper.selectById(1L)).thenReturn(existingCoach());
        when(coachMapper.countCourseByCoachId(1L)).thenReturn(2);

        assertThatThrownBy(() -> coachService.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessage("该教练名下仍有课程，无法删除");

        verify(coachMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除：名下无课程时正常删除")
    void deleteShouldRemoveCoachWithoutCourses() {
        when(coachMapper.selectById(4L)).thenReturn(existingCoach());
        when(coachMapper.countCourseByCoachId(4L)).thenReturn(0);
        when(coachMapper.deleteById(4L)).thenReturn(1);

        coachService.delete(4L);

        verify(coachMapper).deleteById(4L);
    }

    @Test
    @DisplayName("分页：关键字去空格后传给 SQL，页码/每页大小做下限保护")
    void pageShouldTrimKeywordAndNormalizePaging() {
        Page<CoachVO> page = new Page<>(1, 10);
        CoachVO vo = new CoachVO();
        vo.setId(1L);
        vo.setName("王老师");
        page.setRecords(List.of(vo));
        page.setTotal(1);

        when(coachMapper.selectPageVO(any(IPage.class), eq("王"), eq(1))).thenReturn(page);

        PageResult<CoachVO> result = coachService.page("  王  ", 1, 0, 0);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getName()).isEqualTo("王老师");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<IPage<CoachVO>> captor = ArgumentCaptor.forClass(IPage.class);
        verify(coachMapper).selectPageVO(captor.capture(), eq("王"), eq(1));
        assertThat(captor.getValue().getCurrent()).isEqualTo(1);
        assertThat(captor.getValue().getSize()).isEqualTo(1);
    }

    @Test
    @DisplayName("下拉选项：直接返回 Mapper 查询到的在职教练")
    void listOptionsShouldReturnMapperResult() {
        List<CoachOptionVO> options = List.of(new CoachOptionVO(1L, "王老师"));
        when(coachMapper.selectOptions()).thenReturn(options);

        assertThat(coachService.listOptions()).isSameAs(options);
    }
}
