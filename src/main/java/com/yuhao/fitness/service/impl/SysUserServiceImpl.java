package com.yuhao.fitness.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.RegisterDTO;
import com.yuhao.fitness.entity.SysUser;
import com.yuhao.fitness.mapper.SysUserMapper;
import com.yuhao.fitness.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户服务实现。
 */
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    private static final String ROLE_STUDENT = "STUDENT";
    private static final int STATUS_ENABLED = 1;
    private static final String MSG_USERNAME_EXISTS = "用户名已存在";
    private static final String MSG_PHONE_EXISTS = "手机号已被注册";

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterDTO dto) {
        // 先查再插，配合唯一索引捕获异常做双保险
        if (getByUsername(dto.getUsername()) != null) {
            throw new BizException(ResultCode.PARAM_ERROR, MSG_USERNAME_EXISTS);
        }
        if (getByPhone(dto.getPhone()) != null) {
            throw new BizException(ResultCode.PARAM_ERROR, MSG_PHONE_EXISTS);
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setPhone(dto.getPhone());
        user.setRole(ROLE_STUDENT);
        user.setStatus(STATUS_ENABLED);
        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            // 并发下唯一索引兜底，按冲突的索引名区分提示
            String detail = ex.getMessage() == null ? "" : ex.getMessage();
            throw new BizException(ResultCode.PARAM_ERROR,
                    detail.contains("uk_phone") ? MSG_PHONE_EXISTS : MSG_USERNAME_EXISTS);
        }
    }

    @Override
    public SysUser getByUsername(String username) {
        return sysUserMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
    }

    /** 手机号是否已被注册 */
    private SysUser getByPhone(String phone) {
        return sysUserMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, phone));
    }

    @Override
    public SysUser getById(Long id) {
        return sysUserMapper.selectById(id);
    }
}
