package com.siyuan.web;

import com.siyuan.config.AppClock;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.exception.BizException;
import com.siyuan.repository.*;
import com.siyuan.service.ClosureService;
import com.siyuan.service.CreditService;
import com.siyuan.service.SpaceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

/**
 * 管理端控制器：预约总览、空间管理、临时停用、违约处理、操作日志、演示时钟。
 *
 * <p>所有 /admin/** 路径均已在 AppInterceptor 中统一校验管理员权限（FR-02）。
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final SpaceService spaceService;
    private final ClosureService closureService;
    private final CreditService creditService;
    private final SpaceRepository spaceRepository;
    private final ReservationRepository reservationRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final ClosureRepository closureRepository;
    private final PenaltyRepository penaltyRepository;
    private final AuditLogRepository auditLogRepository;
    private final AppClock clock;

    public AdminController(SpaceService spaceService,
                           ClosureService closureService,
                           CreditService creditService,
                           SpaceRepository spaceRepository,
                           ReservationRepository reservationRepository,
                           WaitlistEntryRepository waitlistRepository,
                           ClosureRepository closureRepository,
                           PenaltyRepository penaltyRepository,
                           AuditLogRepository auditLogRepository,
                           AppClock clock) {
        this.spaceService = spaceService;
        this.closureService = closureService;
        this.creditService = creditService;
        this.spaceRepository = spaceRepository;
        this.reservationRepository = reservationRepository;
        this.waitlistRepository = waitlistRepository;
        this.closureRepository = closureRepository;
        this.penaltyRepository = penaltyRepository;
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    // ---------------- 预约总览（UC-16） ----------------

    @GetMapping("/reservations")
    public String reservations(@RequestParam(required = false) String date, Model model) {
        LocalDate day;
        try {
            day = (date == null || date.isBlank()) ? clock.now().toLocalDate() : LocalDate.parse(date);
        } catch (DateTimeParseException ex) {
            day = clock.now().toLocalDate();
        }
        LocalDateTime dayStart = day.atStartOfDay();
        LocalDateTime dayEnd = day.atTime(23, 59, 59);

        model.addAttribute("date", day.toString());
        model.addAttribute("reservations", reservationRepository.findByStartTimeBetweenOrderByStartTimeAsc(dayStart, dayEnd));
        model.addAttribute("entries", waitlistRepository.findByStartTimeBetweenOrderByJoinedAtAsc(dayStart, dayEnd));
        return "admin/reservations";
    }

    // ---------------- 空间管理（UC-12） ----------------

    @GetMapping("/spaces")
    public String spaces(@RequestParam(required = false) Long edit, Model model) {
        Space editing = (edit != null) ? spaceRepository.findById(edit).orElse(null) : null;
        model.addAttribute("editing", editing);
        model.addAttribute("spaces", spaceRepository.findByDeletedFalseOrderByCampusAscBuildingAscRoomNoAsc());
        return "admin/spaces";
    }

    @PostMapping("/spaces/save")
    public String saveSpace(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                            @RequestParam(required = false) Long spaceId,
                            @RequestParam(defaultValue = "") String name,
                            @RequestParam(defaultValue = "") String campus,
                            @RequestParam(defaultValue = "") String building,
                            @RequestParam(defaultValue = "") String roomNo,
                            @RequestParam(defaultValue = "") String capacity,
                            @RequestParam(defaultValue = "08:00") String openTime,
                            @RequestParam(defaultValue = "22:00") String closeTime,
                            @RequestParam(required = false) String hasProjector,
                            @RequestParam(required = false) String allowDiscussion,
                            @RequestParam(defaultValue = "") String rules,
                            RedirectAttributes ra) {
        try {
            int cap;
            try {
                cap = Integer.parseInt(capacity.trim());
            } catch (NumberFormatException ex) {
                throw new BizException("容量必须是整数");
            }
            var form = new SpaceService.SpaceForm(name, campus, building, roomNo, cap,
                    openTime, closeTime, hasProjector != null, allowDiscussion != null, rules);
            spaceService.save(admin, form, spaceId);
            ra.addFlashAttribute("flashSuccess", "空间资料已保存。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/admin/spaces";
    }

    @PostMapping("/spaces/{id}/toggle")
    public String toggleSpace(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                              @PathVariable Long id, RedirectAttributes ra) {
        try {
            spaceService.toggleActive(admin, id);
            ra.addFlashAttribute("flashSuccess", "空间状态已更新。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/admin/spaces";
    }

    @PostMapping("/spaces/{id}/delete")
    public String deleteSpace(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                              @PathVariable Long id, RedirectAttributes ra) {
        try {
            spaceService.delete(admin, id);
            ra.addFlashAttribute("flashSuccess", "空间已删除。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/admin/spaces";
    }

    // ---------------- 临时停用（UC-13） ----------------

    @GetMapping("/closures")
    public String closures(Model model) {
        model.addAttribute("spaces", spaceRepository.findByDeletedFalseOrderByNameAsc());
        model.addAttribute("closures", closureRepository.findAllByOrderByStartTimeDesc());
        model.addAttribute("fDate", clock.now().toLocalDate().toString());
        model.addAttribute("fStart", "14:00");
        model.addAttribute("fEnd", "18:00");
        return "admin/closures";
    }

    @PostMapping("/closures/add")
    public String addClosure(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                             @RequestParam(required = false) Long spaceId,
                             @RequestParam(defaultValue = "") String date,
                             @RequestParam(defaultValue = "") String start,
                             @RequestParam(defaultValue = "") String end,
                             @RequestParam(defaultValue = "") String reason,
                             @RequestParam(defaultValue = "confirm") String step,
                             Model model,
                             RedirectAttributes ra) {
        LocalDateTime s;
        LocalDateTime e;
        try {
            if (spaceId == null) {
                throw new IllegalArgumentException();
            }
            LocalDate d = LocalDate.parse(date);
            s = LocalDateTime.of(d, LocalTime.parse(start));
            e = LocalDateTime.of(d, LocalTime.parse(end));
        } catch (Exception ex) {
            ra.addFlashAttribute("flashError", "请完整填写空间、日期和时间");
            return "redirect:/admin/closures";
        }

        if ("preview".equals(step)) {
            model.addAttribute("preview", closureService.preview(spaceId, s, e));
            model.addAttribute("fSpaceId", spaceId);
            model.addAttribute("fDate", date);
            model.addAttribute("fStart", start);
            model.addAttribute("fEnd", end);
            model.addAttribute("fReason", reason);
            model.addAttribute("spaces", spaceRepository.findByDeletedFalseOrderByNameAsc());
            model.addAttribute("closures", closureRepository.findAllByOrderByStartTimeDesc());
            return "admin/closures";
        }

        try {
            int count = closureService.create(admin, spaceId, s, e, reason);
            ra.addFlashAttribute("flashSuccess", "停用已生效，共取消 " + count + " 个受影响的预约，并已通知相关学生。");
        } catch (BizException ex) {
            ra.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/admin/closures";
    }

    @PostMapping("/closures/{id}/delete")
    public String deleteClosure(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                                @PathVariable Long id, RedirectAttributes ra) {
        try {
            closureService.remove(admin, id);
            ra.addFlashAttribute("flashSuccess", "已解除停用（之前被取消的预约不会恢复）。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/admin/closures";
    }

    // ---------------- 违约处理（UC-14） ----------------

    @GetMapping("/penalties")
    public String penalties(Model model) {
        model.addAttribute("penalties", penaltyRepository.findAllByOrderByCreatedAtDesc());
        return "admin/penalties";
    }

    @PostMapping("/penalties/{id}/revoke")
    public String revokePenalty(@RequestAttribute(AppInterceptor.ATTR_USER) User admin,
                                @PathVariable Long id,
                                @RequestParam(defaultValue = "") String note,
                                RedirectAttributes ra) {
        try {
            creditService.revokePenalty(admin, id, note);
            ra.addFlashAttribute("flashSuccess", "违约记录已撤销，学生的分数和资格已重新计算。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/admin/penalties";
    }

    // ---------------- 操作日志（FR-18） ----------------

    @GetMapping("/logs")
    public String logs(Model model) {
        model.addAttribute("logs", auditLogRepository.findTop100ByOrderByIdDesc());
        return "admin/logs";
    }

    // ---------------- 演示时钟 ----------------

    @PostMapping("/clock")
    public String adjustClock(@RequestParam(defaultValue = "advance") String action,
                              @RequestParam(defaultValue = "") String minutes,
                              HttpServletRequest request,
                              RedirectAttributes ra) {
        if ("reset".equals(action)) {
            clock.reset();
            ra.addFlashAttribute("flashSuccess", "已恢复为真实时间。");
        } else {
            try {
                long m = Long.parseLong(minutes.trim());
                if (m <= 0) {
                    throw new NumberFormatException();
                }
                clock.advance(m);
                ra.addFlashAttribute("flashSuccess", "系统时间已拨快 " + m + " 分钟。");
            } catch (NumberFormatException ex) {
                ra.addFlashAttribute("flashError", "请输入正整数分钟数");
            }
        }
        String referer = request.getHeader("Referer");
        return "redirect:" + (referer != null && !referer.isBlank() ? referer : "/admin/reservations");
    }
}
