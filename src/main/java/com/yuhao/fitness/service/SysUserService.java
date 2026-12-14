package com.yuhao.fitness.service;

import com.yuhao.fitness.dto.RegisterDTO;
import com.yuhao.fitness.entity.SysUser;

/**
 * 用户服务：注册与查询。
 */
public interface SysUserService {

    /**
     * 注册学员账号，角色固定为 STUDENT，密码加密存储。
     */
    void register(RegisterDTO dto);

    SysUser getByUsername(String username);

    SysUser getById(Long id);
}
