package com.yuhao.fitness.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yuhao.fitness.entity.Reservation;
import com.yuhao.fitness.vo.CourseOptionVO;
import com.yuhao.fitness.vo.ReservationStatVO;
import com.yuhao.fitness.vo.ReservationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约数据访问接口。
 */
@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    /** 统计用户对某课程的有效预约数（走唯一索引 uk_user_active_course） */
    int countActiveByUserAndCourse(@Param("userId") Long userId, @Param("courseId") Long courseId);

    /**
     * 查询与目标时间段冲突的有效预约课程名（区间相交判定）。
     * 排除目标课程本身：同一课程的重复预约由前置重复校验与唯一索引负责，
     * 避免并发下把已提交的同课程预约误判为时间冲突。
     */
    List<String> selectConflictList(@Param("userId") Long userId,
                                    @Param("courseId") Long courseId,
                                    @Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);

    /** 我的预约分页：关联课程与教练，带出 active_course_id 与课程状态供业务层推导；status 支持服务端筛选 */
    IPage<ReservationVO> selectMyPage(IPage<ReservationVO> page,
                                      @Param("userId") Long userId,
                                      @Param("status") String status);

    /** 查询当前用户对指定课程的有效预约，用于课程详情页展示“已预约”提示 */
    ReservationVO selectMyActiveByUserAndCourse(@Param("userId") Long userId,
                                                @Param("courseId") Long courseId);

    /** 后台全部预约分页：关联课程、教练与学员 */
    IPage<ReservationVO> selectAllPage(IPage<ReservationVO> page, @Param("courseId") Long courseId);

    /** 课程预约统计：一条聚合 SQL 完成分组统计 */
    List<ReservationStatVO> selectStatistic(@Param("courseId") Long courseId);

    /** 课程下拉选项（后台统计/预约筛选共用） */
    List<CourseOptionVO> selectCourseOptions();
}
