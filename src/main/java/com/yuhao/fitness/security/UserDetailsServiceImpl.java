package com.yuhao.fitness.security;

import com.yuhao.fitness.entity.SysUser;
import com.yuhao.fitness.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 从数据库加载登录用户。
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserService sysUserService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = sysUserService.getByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        // 禁用账号不在这里抛异常：LoginUser#isEnabled() 返回 false，
        // 由 DaoAuthenticationProvider 的 preAuthenticationChecks 抛出 DisabledException，
        // 否则会被包装成 InternalAuthenticationServiceException 并打印 ERROR 堆栈。
        return new LoginUser(user);
    }
}
