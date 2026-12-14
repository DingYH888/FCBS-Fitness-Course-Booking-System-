package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CoachSaveDTO;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.mapper.CoachMapper;
import com.yuhao.fitness.service.CoachService;
import com.yuhao.fitness.vo.CoachOptionVO;
import com.yuhao.fitness.vo.CoachVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 教练业务实现。
 */
@Service
@RequiredArgsConstructor
public class CoachServiceImpl implements CoachService {

    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 0;

    private final CoachMapper coachMapper;

    @Override
    public PageResult<CoachVO> page(String keyword, Integer status, long current, long size) {
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        Page<CoachVO> page = new Page<>(Math.max(current, 1), Math.max(size, 1));
        IPage<CoachVO> result = coachMapper.selectPageVO(page, kw, status);
        return PageResult.of(result);
    }

    @Override
    public CoachVO getById(Long id) {
        CoachVO vo = coachMapper.selectVOById(id);
        if (vo == null) {
            throw new BizException(ResultCode.NOT_FOUND, "教练不存在");
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(CoachSaveDTO dto) {
        Coach coach = new Coach();
        copyFields(dto, coach);
        coach.setStatus(dto.getStatus() == null ? STATUS_ON : dto.getStatus());
        coachMapper.insert(coach);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CoachSaveDTO dto) {
        Coach coach = requireCoach(id);
        copyFields(dto, coach);
        // 编辑只改资料：状态统一走 changeStatus，避免绕过“停用同步下架课程”的规则
        coachMapper.updateById(coach);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int changeStatus(Long id, Integer status) {
        if (status == null || (status != STATUS_ON && status != STATUS_OFF)) {
            throw new BizException(ResultCode.PARAM_ERROR, "教练状态取值不正确");
        }
        Coach coach = requireCoach(id);
        int offlined = 0;
        if (status == STATUS_OFF) {
            // 停用前批量下架名下已上架课程；预约记录不动，学员仍可在“我的预约”中取消
            List<String> onSaleCourses = coachMapper.selectOnSaleCourseByCoachId(id);
            if (!onSaleCourses.isEmpty()) {
                offlined = coachMapper.offlineCourseByCoachId(id);
            }
        }
        coach.setStatus(status);
        coachMapper.updateById(coach);
        return offlined;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireCoach(id);
        if (coachMapper.countCourseByCoachId(id) > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该教练名下仍有课程，无法删除");
        }
        coachMapper.deleteById(id);
    }

    @Override
    public List<CoachOptionVO> listOptions() {
        return coachMapper.selectOptions();
    }

    private Coach requireCoach(Long id) {
        Coach coach = coachMapper.selectById(id);
        if (coach == null) {
            throw new BizException(ResultCode.NOT_FOUND, "教练不存在");
        }
        return coach;
    }

    private void copyFields(CoachSaveDTO dto, Coach coach) {
        coach.setName(dto.getName().trim());
        coach.setGender(dto.getGender());
        coach.setTitle(dto.getTitle());
        coach.setPhone(StringUtils.hasText(dto.getPhone()) ? dto.getPhone().trim() : null);
        coach.setIntro(dto.getIntro());
        coach.setAvatar(dto.getAvatar());
    }
}
