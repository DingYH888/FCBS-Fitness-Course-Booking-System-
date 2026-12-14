package com.yuhao.fitness.controller.admin;

import com.yuhao.fitness.common.BizException;
import com.yuhao.fitness.common.Result;
import com.yuhao.fitness.common.ResultCode;
import com.yuhao.fitness.dto.CoachSaveDTO;
import com.yuhao.fitness.service.CoachService;
import com.yuhao.fitness.vo.CoachVO;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 后台教练管理控制器，仅管理员可访问。
 */
@Controller
@RequestMapping("/admin/coaches")
@RequiredArgsConstructor
public class AdminCoachController {

    private static final long DEFAULT_SIZE = 10L;
    private static final long MAX_SIZE = 100L;
    private static final long MAX_AVATAR_SIZE = 2L * 1024 * 1024;
    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");
    /** 头像保存目录（源码目录，配合 WebMvcConfig 的 file: 映射即时可访问） */
    private static final Path AVATAR_DIR = Paths.get("src/main/resources/static/upload/coach");

    private static final List<StatusOption> STATUS_OPTIONS = List.of(
            new StatusOption(1, "在职"),
            new StatusOption(0, "离职"));

    private final CoachService coachService;

    /** 列表页 */
    @GetMapping({"", "/"})
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Integer status,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "10") long size,
                       Model model) {
        long safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        long safePage = Math.max(page, 1);
        model.addAttribute("page", coachService.page(keyword, status, safePage, safeSize));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        return "admin/coach/list";
    }

    /** 新增页 */
    @GetMapping("/add")
    public String addForm(Model model) {
        CoachSaveDTO dto = new CoachSaveDTO();
        dto.setGender(1);
        dto.setStatus(1);
        model.addAttribute("coach", dto);
        model.addAttribute("title", "新增教练");
        model.addAttribute("formAction", "/admin/coaches/save");
        model.addAttribute("editing", false);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        return "admin/coach/form";
    }

    /** 编辑页 */
    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        CoachVO vo = coachService.getById(id);
        CoachSaveDTO dto = new CoachSaveDTO();
        dto.setName(vo.getName());
        dto.setGender(vo.getGender());
        dto.setTitle(vo.getTitle());
        dto.setPhone(vo.getPhone());
        dto.setIntro(vo.getIntro());
        dto.setAvatar(vo.getAvatar());
        dto.setStatus(vo.getStatus());
        model.addAttribute("coach", dto);
        model.addAttribute("title", "编辑教练");
        model.addAttribute("formAction", "/admin/coaches/update/" + id);
        model.addAttribute("editing", true);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        return "admin/coach/form";
    }

    /** 新增提交 */
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("coach") CoachSaveDTO dto,
                       BindingResult bindingResult,
                       Model model) {
        if (bindingResult.hasErrors()) {
            return backToForm(model, "新增教练", "/admin/coaches/save", false);
        }
        coachService.save(dto);
        return "redirect:/admin/coaches?success";
    }

    /** 编辑提交 */
    @PostMapping("/update/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("coach") CoachSaveDTO dto,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return backToForm(model, "编辑教练", "/admin/coaches/update/" + id, true);
        }
        coachService.update(id, dto);
        return "redirect:/admin/coaches?success";
    }

    /** 启用/停用：停用会同步下架名下已上架课程，已有预约保留 */
    @PostMapping("/status/{id}")
    public String changeStatus(@PathVariable Long id,
                               @RequestParam Integer status,
                               RedirectAttributes redirectAttributes) {
        try {
            int offlined = coachService.changeStatus(id, status);
            String message = status != null && status == 0
                    ? (offlined > 0
                        ? "教练已停用，名下 " + offlined + " 门已上架课程已同步下架，学员已有预约记录保留"
                        : "教练已停用")
                    : "教练已启用";
            redirectAttributes.addFlashAttribute("success", message);
        } catch (BizException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/coaches";
    }

    /** 删除教练 */
    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            coachService.delete(id);
            redirectAttributes.addFlashAttribute("success", "教练已删除");
        } catch (BizException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/coaches";
    }

    /**
     * 头像上传：jpg/jpeg/png/webp，≤ 2MB，文件名使用 UUID。
     */
    @PostMapping("/upload")
    @ResponseBody
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_AVATAR_SIZE) {
            throw new BizException(ResultCode.PARAM_ERROR, "头像大小不能超过 2MB");
        }
        String original = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), ""));
        String extension = StringUtils.getFilenameExtension(original);
        extension = extension == null ? "" : extension.toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ResultCode.PARAM_ERROR, "仅支持 jpg/jpeg/png/webp 格式的图片");
        }
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try {
            Files.createDirectories(AVATAR_DIR);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, AVATAR_DIR.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new BizException(ResultCode.BIZ_ERROR, "头像保存失败，请稍后重试");
        }
        return Result.success(Map.of("url", "/upload/coach/" + filename));
    }

    private String backToForm(Model model, String title, String formAction, boolean editing) {
        model.addAttribute("title", title);
        model.addAttribute("formAction", formAction);
        model.addAttribute("editing", editing);
        model.addAttribute("statusOptions", STATUS_OPTIONS);
        return "admin/coach/form";
    }

    /** 表单状态下拉选项 */
    @Getter
    @AllArgsConstructor
    public static class StatusOption {
        private final Integer value;
        private final String label;
    }
}
