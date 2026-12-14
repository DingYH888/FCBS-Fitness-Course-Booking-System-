package com.yuhao.fitness.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 临时验收控制器：阶段 4 建立正式前台/后台控制器后删除。
 */
@RestController
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "fitness-booking started";
    }
}
