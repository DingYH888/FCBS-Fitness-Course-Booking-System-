package com.yuhao.fitness.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yuhao.fitness.entity.Course;
import com.yuhao.fitness.vo.CourseAdminVO;
import com.yuhao.fitness.vo.CoursePortalVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 课程数据访问接口。
 */
@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /** 后台分页查询（关联教练取姓名，支持名称模糊、状态、教练过滤） */
    IPage<CourseAdminVO> selectAdminPage(IPage<CourseAdminVO> page,
                                        @Param("keyword") String keyword,
                                        @Param("status") Integer status,
                                        @Param("coachId") Long coachId);

    /** 后台按主键查询详情 */
    CourseAdminVO selectAdminById(@Param("id") Long id);

    /** 前台分页查询：SQL 中限定已上架且未结束，按开始时间升序 */
    IPage<CoursePortalVO> selectPortalPage(IPage<CoursePortalVO> page,
                                           @Param("keyword") String keyword);

    /** 前台课程详情：同样只返回已上架且未结束的课程 */
    CoursePortalVO selectPortalDetail(@Param("id") Long id);

    /** 统计课程的有效预约数，用于删除前校验 */
    int countActiveReservationByCourseId(@Param("courseId") Long courseId);

    /** 预约成功时名额 +1：条件更新，防止超卖 */
    int increaseBookedCount(@Param("id") Long id);

    /** 取消预约时名额 -1：仅当计数大于 0 时生效 */
    int decreaseBookedCount(@Param("id") Long id);
}
