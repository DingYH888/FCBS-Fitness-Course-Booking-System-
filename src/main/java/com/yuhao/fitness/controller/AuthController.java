package com.yuhao.fitness.controller;

import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.dto.RegisterDTO;
import com.yuhao.fitness.service.SysUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * 登录与注册页面控制器。
 * <p>
 * 退出登录由 Spring Security 的 logout 过滤器接管，无需在此实现。
 */
@Controller
@RequiredArgsConstructor
public class AuthController {

    private final SysUserService sysUserService;

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("title", "登录");
        return "portal/login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        if (!model.containsAttribute("registerDTO")) {
            model.addAttribute("registerDTO", new RegisterDTO());
        }
        model.addAttribute("title", "学员注册");
        return "portal/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("registerDTO") RegisterDTO dto,
                           BindingResult bindingResult,
                           Model model) {
        model.addAttribute("title", "学员注册");
        if (bindingResult.hasErrors()) {
            return "portal/register";
        }
        try {
            sysUserService.register(dto);
        } catch (BizException ex) {
            // 用户名/手机号重复等业务失败回填到对应表单字段，避免整页跳转到错误页丢失输入
            String message = ex.getMessage();
            String field = message != null && message.contains("手机号") ? "phone" : "username";
            bindingResult.rejectValue(field, "register.failed", message);
            return "portal/register";
        }
        return "redirect:/login?registered";
    }
}
