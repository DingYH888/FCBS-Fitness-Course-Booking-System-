package com.yuhao.fitness.controller.portal;

import com.yuhao.fitness.security.LoginUser;
import com.yuhao.fitness.service.CourseService;
import com.yuhao.fitness.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 前台课程浏览控制器，未登录用户亦可浏览课程列表与详情。
 */
@Controller
@RequestMapping("/portal/courses")
@RequiredArgsConstructor
public class PortalCourseController {

    private static final long DEFAULT_SIZE = 12L;
    private static final long MAX_SIZE = 100L;

    private final CourseService courseService;
    private final ReservationService reservationService;

    /** 前台课程列表：只含已上架且未结束的课程 */
    @GetMapping({"", "/"})
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "12") long size,
                       Model model) {
        long safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safePage = Math.max(page, 1);
        model.addAttribute("page", courseService.pagePortal(keyword, safePage, safeSize));
        model.addAttribute("keyword", keyword);
        return "portal/course/list";
    }

    /** 前台课程详情：已下架或已结束时不可访问；登录用户额外展示自己的有效预约 */
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @AuthenticationPrincipal LoginUser loginUser,
                         Model model) {
        model.addAttribute("course", courseService.getPortalById(id));
        // 仅学员展示自己的预约信息；管理员进入前台只读浏览课程
        if (loginUser != null && "STUDENT".equals(loginUser.getSysUser().getRole())) {
            model.addAttribute("myReservation",
                    reservationService.getMyActiveReservation(loginUser.getUserId(), id));
        }
        return "portal/course/detail";
    }
}
