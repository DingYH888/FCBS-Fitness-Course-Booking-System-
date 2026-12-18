package com.yuhao.fitness.controller.portal;

import com.yuhao.fitness.security.LoginUser;
import com.yuhao.fitness.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 前台预约控制器：预约、取消、我的预约。
 * 业务判断全部在 Service 层，失败由全局异常处理转为错误提示。
 */
@Controller
@RequestMapping("/portal/reservations")
@RequiredArgsConstructor
public class PortalReservationController {

    private static final long DEFAULT_SIZE = 10L;
    private static final long MAX_SIZE = 100L;

    private final ReservationService reservationService;

    /** 我的预约列表，可按状态筛选（reserved/completed/cancelled） */
    @GetMapping({"", "/"})
    public String list(@RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "10") long size,
                       @RequestParam(required = false) String status,
                       @AuthenticationPrincipal LoginUser loginUser,
                       Model model) {
        long safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safePage = Math.max(page, 1);
        model.addAttribute("page",
                reservationService.pageMyReservations(loginUser.getUserId(), status, safePage, safeSize));
        return "portal/reservation/list";
    }

    /** 预约课程 */
    @PostMapping("/reserve/{courseId}")
    public String reserve(@PathVariable Long courseId,
                          @AuthenticationPrincipal LoginUser loginUser,
                          RedirectAttributes redirectAttributes) {
        reservationService.reserve(loginUser.getUserId(), courseId);
        redirectAttributes.addAttribute("success", "预约成功");
        return "redirect:/portal/reservations";
    }

    /** 取消预约 */
    @PostMapping("/cancel/{id}")
    public String cancel(@PathVariable Long id,
                         @AuthenticationPrincipal LoginUser loginUser,
                         RedirectAttributes redirectAttributes) {
        reservationService.cancel(loginUser.getUserId(), id);
        redirectAttributes.addAttribute("success", "已取消");
        return "redirect:/portal/reservations";
    }
}
