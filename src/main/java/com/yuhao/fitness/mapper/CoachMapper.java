package com.yuhao.fitness.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yuhao.fitness.entity.Coach;
import com.yuhao.fitness.vo.CoachOptionVO;
import com.yuhao.fitness.vo.CoachVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 教练数据访问接口。
 */
@Mapper
public interface CoachMapper extends BaseMapper<Coach> {

    /** 后台分页查询（含性别/状态文案与在架课程数） */
    IPage<CoachVO> selectPageVO(IPage<CoachVO> page,
                                @Param("keyword") String keyword,
                                @Param("status") Integer status);

    /** 按主键查询详情 */
    CoachVO selectVOById(@Param("id") Long id);

    /** 查询教练名下已上架课程的名称列表，用于停用前的风险提示 */
    List<String> selectOnSaleCourseByCoachId(@Param("coachId") Long coachId);

    /** 统计教练名下课程总数（含已下架），用于删除前校验 */
    int countCourseByCoachId(@Param("coachId") Long coachId);

    /** 将教练名下所有已上架课程批量下架 */
    int offlineCourseByCoachId(@Param("coachId") Long coachId);

    /** 在职教练下拉选项 */
    List<CoachOptionVO> selectOptions();
}
