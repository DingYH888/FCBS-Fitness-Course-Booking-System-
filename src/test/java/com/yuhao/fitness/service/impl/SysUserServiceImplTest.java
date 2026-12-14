package com.yuhao.fitness.service.impl;

import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.RegisterDTO;
import com.yuhao.fitness.entity.SysUser;
import com.yuhao.fitness.mapper.SysUserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 注册业务单元测试：不启动 Spring 容器，Mapper 使用 Mockito 桩，
 * 密码编码器使用真实的 BCryptPasswordEncoder 以验证密文格式与可校验性。
 */
@ExtendWith(MockitoExtension.class)
class SysUserServiceImplTest {

    @Mock
    private SysUserMapper sysUserMapper;

    @Spy
    private BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private SysUserServiceImpl sysUserService;

    private RegisterDTO buildDto() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("newstudent");
        dto.setPassword("abc123456");
        dto.setConfirmPassword("abc123456");
        dto.setRealName("测试学员");
        dto.setPhone("13912345678");
        return dto;
    }

    @Test
    @DisplayName("注册成功：角色固定 STUDENT、状态启用、密码以 BCrypt 密文落库")
    void registerShouldPersistStudentWithEncryptedPassword() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);
        when(sysUserMapper.insert(any(SysUser.class))).thenReturn(1);

        sysUserService.register(buildDto());

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserMapper).insert(captor.capture());
        SysUser saved = captor.getValue();

        assertThat(saved.getUsername()).isEqualTo("newstudent");
        assertThat(saved.getRole()).isEqualTo("STUDENT");
        assertThat(saved.getStatus()).isEqualTo(1);
        assertThat(saved.getRealName()).isEqualTo("测试学员");
        assertThat(saved.getPhone()).isEqualTo("13912345678");
        // 明文不得落库，且必须能被 BCrypt 校验通过
        assertThat(saved.getPassword()).isNotEqualTo("abc123456");
        assertThat(saved.getPassword()).startsWith("$2a$");
        assertThat(passwordEncoder.matches("abc123456", saved.getPassword())).isTrue();
    }

    @Test
    @DisplayName("用户名重复：先查命中即抛业务异常，且不再执行插入")
    void registerShouldRejectDuplicateUsername() {
        SysUser existing = new SysUser();
        existing.setUsername("newstudent");
        when(sysUserMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> sysUserService.register(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("用户名已存在")
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ResultCode.PARAM_ERROR.getCode()));

        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    @DisplayName("手机号重复：命中已注册手机号即拒绝，且不执行插入")
    void registerShouldRejectDuplicatePhone() {
        SysUser existing = new SysUser();
        existing.setUsername("other");
        existing.setPhone("13912345678");
        // 第一次查用户名返回 null，第二次查手机号返回已存在用户
        when(sysUserMapper.selectOne(any())).thenReturn(null, existing);

        assertThatThrownBy(() -> sysUserService.register(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("手机号已被注册");

        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    @DisplayName("并发下手机号唯一键冲突：按 uk_phone 转换为手机号提示")
    void registerShouldConvertDuplicatePhoneKey() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);
        when(sysUserMapper.insert(any(SysUser.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry '13912345678' for key 'sys_user.uk_phone'"));

        assertThatThrownBy(() -> sysUserService.register(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("手机号已被注册");
    }

    @Test
    @DisplayName("并发插入触发唯一索引冲突：DuplicateKeyException 转为业务异常")
    void registerShouldConvertDuplicateKeyException() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);
        when(sysUserMapper.insert(any(SysUser.class)))
                .thenThrow(new DuplicateKeyException("uk_username"));

        assertThatThrownBy(() -> sysUserService.register(buildDto()))
                .isInstanceOf(BizException.class)
                .hasMessage("用户名已存在");
    }

    @Test
    @DisplayName("同一明文两次加密得到不同密文（盐值随机），但都能校验通过")
    void passwordEncoderShouldSaltEveryEncode() {
        String raw = "123456";
        String first = passwordEncoder.encode(raw);
        String second = passwordEncoder.encode(raw);

        assertThat(first).isNotEqualTo(second);
        assertThat(first).hasSize(60);
        assertThat(passwordEncoder.matches(raw, first)).isTrue();
        assertThat(passwordEncoder.matches(raw, second)).isTrue();
        assertThat(passwordEncoder.matches("wrong", first)).isFalse();
    }

    @Test
    @DisplayName("按用户名查询：不存在时返回 null，供登录流程判断")
    void getByUsernameShouldReturnNullWhenAbsent() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);

        assertThat(sysUserService.getByUsername("nobody")).isNull();
    }

    @Test
    @DisplayName("按 ID 查询直接走 Mapper 主键查询")
    void getByIdShouldDelegateToMapper() {
        SysUser user = new SysUser();
        user.setId(1L);
        when(sysUserMapper.selectById(1L)).thenReturn(user);

        assertThat(sysUserService.getById(1L)).isSameAs(user);
    }
}
