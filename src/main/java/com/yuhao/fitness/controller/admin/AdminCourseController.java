package com.yuhao.fitness.controller.admin;

import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.Result;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CourseSaveDTO;
import com.yuhao.fitness.service.CoachService;
import com.yuhao.fitness.service.CourseService;
import com.yuhao.fitness.vo.CoachOptionVO;
import com.yuhao.fitness.vo.CourseAdminVO;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 后台课程管理控制器，仅管理员可访问。
 */
@Controller
@RequestMapping("/admin/courses")
@RequiredArgsConstructor
public class AdminCourseController {

    private static final long DEFAULT_SIZE = 10L;
    private static final long MAX_SIZE = 100L;
    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");
    /** 配图保存目录（源码目录，配合 WebMvcConfig 的 file: 映射即时可访问） */
    private static final Path IMAGE_DIR = Paths.get("src/main/resources/static/upload/course");

    private static final List<StatusOption> STATUS_OPTIONS = List.of(
            new StatusOption(1, "已上架"),
            new StatusOption(0, "已下架"));

    private final CourseService courseService;
    private final CoachService coachService;

    /** 列表页 */
    @GetMapping({"", "/"})
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Integer status,
                       @RequestParam(required = false) Long coachId,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "10") long size,
                       Model model) {
        long safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safePage = Math.max(page, 1);
        model.addAttribute("page", courseService.pageAdmin(keyword, status, coachId, safePage, safeSize));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("coachId", coachId);
        model.addAttribute("coachOptions", coachService.listOptions());
        return "admin/course/list";
    }

    /** 新增页 */
    @GetMapping("/add")
    public String addForm(Model model) {
        CourseSaveDTO dto = new CourseSaveDTO();
        dto.setCapacity(20);
        dto.setStatus(1);
        model.addAttribute("course", dto);
        model.addAttribute("title", "新增课程");
        model.addAttribute("formAction", "/admin/courses/save");
        model.addAttribute("editing", false);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        model.addAttribute("coachOptions", coachService.listOptions());
        return "admin/course/form";
    }

    /** 编辑页 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        CourseAdminVO vo = courseService.getAdminById(id);
        CourseSaveDTO dto = new CourseSaveDTO();
        dto.setName(vo.getName());
        dto.setCoachId(vo.getCoachId());
        dto.setStartTime(vo.getStartTime());
        dto.setEndTime(vo.getEndTime());
        dto.setCapacity(vo.getCapacity());
        dto.setIntro(vo.getIntro());
        dto.setImage(vo.getImage());
        dto.setStatus(vo.getStatus());
        model.addAttribute("course", dto);
        model.addAttribute("title", "编辑课程");
        model.addAttribute("formAction", "/admin/courses/update/" + id);
        model.addAttribute("editing", true);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        model.addAttribute("coachOptions", buildEditCoachOptions(vo));
        model.addAttribute("courseStatus", vo.getStatus());
        model.addAttribute("bookedCount", vo.getBookedCount());
        return "admin/course/form";
    }

    /** 新增提交 */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("course") CourseSaveDTO dto,
                       BindingResult bindingResult,
                       Model model) {
        if (bindingResult.hasErrors()) {
            return backToForm(model, "新增课程", "/admin/courses/save", false);
        }
        try {
            courseService.save(dto);
        } catch (BizException ex) {
            model.addAttribute("error", ex.getMessage());
            return backToForm(model, "新增课程", "/admin/courses/save", false);
        }
        return "redirect:/admin/courses?success";
    }

    /** 编辑提交 */
    @PostMapping("/update/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("course") CourseSaveDTO dto,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return backToEditForm(id, model);
        }
        try {
            courseService.update(id, dto);
        } catch (BizException ex) {
            model.addAttribute("error", ex.getMessage());
            return backToEditForm(id, model);
        }
        return "redirect:/admin/courses?success";
    }

    /** 上架/下架 */
    @PostMapping("/status/{id}")
    public String changeStatus(@PathVariable Long id,
                               @RequestParam Integer status,
                               RedirectAttributes redirectAttributes) {
        try {
            courseService.changeStatus(id, status);
            redirectAttributes.addFlashAttribute("success",
                    status != null && status == 1 ? "课程已上架" : "课程已下架，前台不再展示，已有预约记录保留");
        } catch (BizException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/courses";
    }

    /** 删除课程 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            courseService.delete(id);
            redirectAttributes.addFlashAttribute("success", "课程已删除");
        } catch (BizException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/courses";
    }

    /**
     * 课程配图上传：jpg/jpeg/png/webp，≤ 2MB，文件名使用 UUID。
     */
    @PostMapping("/upload")
    @ResponseBody
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BizException(ResultCode.PARAM_ERROR, "课程配图大小不能超过 2MB");
        }
        String original = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), ""));
        String extension = StringUtils.getFilenameExtension(original);
        extension = extension == null ? "" : extension.toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ResultCode.PARAM_ERROR, "仅支持 jpg/jpeg/png/webp 格式的图片");
        }
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try {
            Files.createDirectories(IMAGE_DIR);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, IMAGE_DIR.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new BizException(ResultCode.BIZ_ERROR, "配图保存失败，请稍后重试");
        }
        return Result.success(Map.of("url", "/upload/course/" + filename));
    }

    /**
     * 编辑页教练下拉：默认只含在职教练；若课程当前教练已离职，则补一条带标记的选项，
     * 避免下拉框静默选中其他人导致保存时改错教练。
     */
    private List<CoachOptionVO> buildEditCoachOptions(CourseAdminVO vo) {
        List<CoachOptionVO> options = new ArrayList<>(coachService.listOptions());
        boolean containsCurrent = options.stream()
                .anyMatch(option -> Objects.equals(option.getId(), vo.getCoachId()));
        if (!containsCurrent) {
            options.add(0, new CoachOptionVO(vo.getCoachId(), vo.getCoachName() + "（已离职）"));
        }
        return options;
    }

    /**
     * 编辑提交失败时回到表单：状态与教练选项以数据库为准。
     * 编辑表单不提交 status，若直接复用表单对象会导致状态徽标误显示“已下架”；
     * 同理，已离职教练若不在在职选项里，重新渲染会丢失原选项并可能被改绑其他教练。
     */
    private String backToEditForm(Long id, Model model) {
        CourseAdminVO vo = courseService.getAdminById(id);
        model.addAttribute("title", "编辑课程");
        model.addAttribute("formAction", "/admin/courses/update/" + id);
        model.addAttribute("editing", true);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        model.addAttribute("coachOptions", buildEditCoachOptions(vo));
        model.addAttribute("courseStatus", vo.getStatus());
        model.addAttribute("bookedCount", vo.getBookedCount());
        return "admin/course/form";
    }

    private String backToForm(Model model, String title, String formAction, boolean editing) {
        model.addAttribute("title", title);
        model.addAttribute("formAction", formAction);
        model.addAttribute("editing", editing);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        model.addAttribute("coachOptions", coachService.listOptions());
        return "admin/course/form";
    }

    /** 表单状态下拉选项 */
    @Getter
    @AllArgsConstructor
    public static class StatusOption {
        private final Integer value;
        private final String label;
    }
}
