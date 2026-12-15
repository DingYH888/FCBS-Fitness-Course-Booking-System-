package com.yuhao.fitness.controller.admin;

import com.yuhao.fitness.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 后台预约管理控制器：全部预约列表与按课程统计。
 */
@Controller
@RequestMapping("/admin/reservations")
@RequiredArgsConstructor
public class AdminReservationController {

    private static final long DEFAULT_SIZE = 10L;
    private static final long MAX_SIZE = 100L;

    private final ReservationService reservationService;

    /** 全部预约列表，可按课程过滤 */
    @GetMapping({"", "/"})
    public String list(@RequestParam(required = false) Long courseId,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "10") long size,
                       Model model) {
        long safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safePage = Math.max(page, 1);
        model.addAttribute("page", reservationService.pageAll(courseId, safePage, safeSize));
        model.addAttribute("courseId", courseId);
        model.addAttribute("courseOptions", reservationService.listCourseOptions());
        return "admin/reservation/list";
    }

    /** 预约统计：一条聚合 SQL 按课程分组 */
    @GetMapping("/statistic")
    public String statistic(@RequestParam(required = false) Long courseId, Model model) {
        model.addAttribute("stats", reservationService.statistic(courseId));
        model.addAttribute("courseId", courseId);
        model.addAttribute("courseOptions", reservationService.listCourseOptions());
        return "admin/reservation/statistic";
    }
}
