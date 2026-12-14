package com.yuhao.fitness.service;

import com.yuhao.fitness.common.PageResult;
import com.yuhao.fitness.dto.CoachSaveDTO;
import com.yuhao.fitness.vo.CoachOptionVO;
import com.yuhao.fitness.vo.CoachVO;

import java.util.List;

/**
 * 教练业务接口（仅后台管理员使用）。
 */
public interface CoachService {

    /** 分页查询：支持姓名模糊、状态过滤，按创建时间倒序 */
    PageResult<CoachVO> page(String keyword, Integer status, long current, long size);

    /** 查询详情，不存在时抛业务异常 */
    CoachVO getById(Long id);

    /** 新增教练 */
    void save(CoachSaveDTO dto);

    /** 编辑教练 */
    void update(Long id, CoachSaveDTO dto);

    /**
     * 启用/停用教练。
     * 停用时若名下有已上架课程，会同步批量下架（已有预约记录保留）。
     *
     * @return 本次被同步下架的课程数量
     */
    int changeStatus(Long id, Integer status);

    /** 删除教练：名下存在课程时禁止删除 */
    void delete(Long id);

    /** 在职教练下拉选项 */
    List<CoachOptionVO> listOptions();
}
