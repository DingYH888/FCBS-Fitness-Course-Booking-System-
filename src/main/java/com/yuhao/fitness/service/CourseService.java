package com.yuhao.fitness.service;

import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.dto.CourseSaveDTO;
import com.yuhao.fitness.vo.CourseAdminVO;
import com.yuhao.fitness.vo.CoursePortalVO;

/**
 * 课程业务接口，同时服务后台维护与前台浏览。
 */
public interface CourseService {

    /** 后台分页查询：支持名称模糊、状态、教练过滤 */
    PageResult<CourseAdminVO> pageAdmin(String keyword, Integer status, Long coachId, long current, long size);

    /** 后台查询详情，不存在时抛业务异常 */
    CourseAdminVO getAdminById(Long id);

    /** 新增课程：bookedCount 初始为 0 */
    void save(CourseSaveDTO dto);

    /** 编辑课程：容量不得小于已预约人数，状态统一走 changeStatus */
    void update(Long id, CourseSaveDTO dto);

    /**
     * 上下架课程。
     * 上架时校验授课教练在职、课程未结束。
     *
     * @param status 1 上架 / 0 下架
     */
    void changeStatus(Long id, Integer status);

    /** 删除课程：已有有效预约时禁止删除 */
    void delete(Long id);

    /** 前台分页查询：仅已上架且未结束的课程，按开始时间升序 */
    PageResult<CoursePortalVO> pagePortal(String keyword, long current, long size);

    /** 前台课程详情：已下架或已结束时抛出 COURSE_OFFLINE */
    CoursePortalVO getPortalById(Long id);

    /** 名额 +1（条件更新，返回影响行数） */
    int increaseBookedCount(Long courseId);

    /** 名额 -1（条件更新，返回影响行数） */
    int decreaseBookedCount(Long courseId);
}
