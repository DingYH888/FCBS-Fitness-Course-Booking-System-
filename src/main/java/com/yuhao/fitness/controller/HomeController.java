package com.yuhao.fitness.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 站点根路径入口：统一跳转到前台课程列表。
 * 未登录访问时由 Spring Security 拦截并重定向到登录页。
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "redirect:/portal/courses";
    }
}
