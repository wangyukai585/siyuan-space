package com.siyuan.web;

import com.siyuan.config.AppClock;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.User;
import com.siyuan.exception.BizException;
import com.siyuan.repository.NotificationRepository;
import com.siyuan.repository.PenaltyRepository;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.WaitlistEntryRepository;
import com.siyuan.service.BookingService;
import com.siyuan.service.CreditService;
import com.siyuan.service.SpaceService;
import com.siyuan.service.WaitlistService;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;

/**
 * 学生端控制器：空间查询、预约、候补、签到签退、个人中心。
 *
 * <p>控制器严格只做三件事：解析表单参数 → 调用服务层 → 展示结果或重定向。
 * 所有业务规则都在服务层校验，抛出的 BizException 统一转为页面提示。
 */
@Controller
public class StudentController {

    private final SpaceService spaceService;
    private final BookingService bookingService;
    private final WaitlistService waitlistService;
    private final CreditService creditService;
    private final ReservationRepository reservationRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final PenaltyRepository penaltyRepository;
    private final NotificationRepository notificationRepository;
    private final AppClock clock;

    public StudentController(SpaceService spaceService,
                             BookingService bookingService,
                             WaitlistService waitlistService,
                             CreditService creditService,
                             ReservationRepository reservationRepository,
                             WaitlistEntryRepository waitlistRepository,
                             PenaltyRepository penaltyRepository,
                             NotificationRepository notificationRepository,
                             AppClock clock) {
        this.spaceService = spaceService;
        this.bookingService = bookingService;
        this.waitlistService = waitlistService;
        this.creditService = creditService;
        this.reservationRepository = reservationRepository;
        this.waitlistRepository = waitlistRepository;
        this.penaltyRepository = penaltyRepository;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    /** 查询空间页（UC-02）。查询条件放 GET 参数中，方便刷新和返回。 */
    @GetMapping("/")
    public String search(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                         @RequestParam(required = false) String date,
                         @RequestParam(required = false) String start,
                         @RequestParam(required = false) String end,
                         @RequestParam(required = false) String people,
                         @RequestParam(required = false, defaultValue = "") String campus,
                         @RequestParam(required = false) String projector,
                         @RequestParam(required = false) String discussion,
                         Model model) {
        if (user.isAdmin()) {
            return "redirect:/admin/reservations";
        }
        LocalDateTime now = clock.now();
        List<SpaceService.SpaceSearchResult> results = null;
        if (date != null && !date.isBlank()) {
            try {
                SlotParam slot = parseSlot(date, start, end, people);
                results = spaceService.search(slot.start(), slot.end(), slot.people(),
                        campus, projector != null, discussion != null);
            } catch (BizException e) {
                model.addAttribute("flashError", e.getMessage());
            }
        }

        // 默认查询条件：今天、下一个整点、使用 1 小时
        int nextHour = Math.min(Math.max(now.plusHours(1).getHour(), 8), 21);
        model.addAttribute("results", results);
        model.addAttribute("qDate", (date != null && !date.isBlank()) ? date : now.toLocalDate().toString());
        model.addAttribute("qStart", (start != null && !start.isBlank()) ? start : String.format("%02d:00", nextHour));
        model.addAttribute("qEnd", (end != null && !end.isBlank()) ? end : String.format("%02d:00", nextHour + 1));
        model.addAttribute("qPeople", (people != null && !people.isBlank()) ? people : "1");
        model.addAttribute("qCampus", campus);
        model.addAttribute("qProjector", projector != null);
        model.addAttribute("qDiscussion", discussion != null);
        model.addAttribute("campuses", spaceService.listCampuses());
        model.addAttribute("suspended", user.isSuspended(now));
        return "search";
    }

    /** 提交预约（UC-03）。 */
    @PostMapping("/reserve")
    public String reserve(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                          @RequestParam Long spaceId,
                          @RequestParam String date,
                          @RequestParam String start,
                          @RequestParam String end,
                          @RequestParam String people,
                          RedirectAttributes ra) {
        try {
            SlotParam slot = parseSlot(date, start, end, people);
            bookingService.create(user.getId(), spaceId, slot.start(), slot.end(), slot.people());
            ra.addFlashAttribute("flashSuccess", "预约成功！请按时到场签到。");
            return "redirect:/me";
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
            return redirectSearch(ra, date, start, end, people);
        }
    }

    /** 加入候补（UC-05）。 */
    @PostMapping("/waitlist/join")
    public String joinWaitlist(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                               @RequestParam Long spaceId,
                               @RequestParam String date,
                               @RequestParam String start,
                               @RequestParam String end,
                               @RequestParam String people,
                               RedirectAttributes ra) {
        try {
            SlotParam slot = parseSlot(date, start, end, people);
            waitlistService.join(user.getId(), spaceId, slot.start(), slot.end(), slot.people());
            ra.addFlashAttribute("flashSuccess", "已加入候补。房间空出后会通知你，请留意个人中心。");
            return "redirect:/me";
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
            return redirectSearch(ra, date, start, end, people);
        }
    }

    /** 个人中心（UC-15）：只查询当前登录用户自己的预约、候补、违约和通知（NFR-04）。 */
    @GetMapping("/me")
    public String me(@RequestAttribute(AppInterceptor.ATTR_USER) User user, Model model) {
        LocalDateTime now = clock.now();
        List<Reservation> all = reservationRepository.findByUserIdOrderByStartTimeDesc(user.getId());
        List<Reservation> active = new java.util.ArrayList<>(all.stream().filter(r -> r.getStatus().isActive()).toList());
        Collections.reverse(active); // 进行中的按开始时间从近到远排
        List<Reservation> past = all.stream().filter(r -> !r.getStatus().isActive()).limit(10).toList();

        model.addAttribute("activeReservations", active);
        model.addAttribute("pastReservations", past);
        model.addAttribute("entries", waitlistRepository.findTop10ByUserIdOrderByJoinedAtDesc(user.getId()));
        model.addAttribute("penalties", penaltyRepository.findByUserIdOrderByCreatedAtDesc(user.getId()));
        model.addAttribute("notifications", notificationRepository.findTop15ByUserIdOrderByIdDesc(user.getId()));
        model.addAttribute("points", creditService.currentPoints(user.getId()));
        model.addAttribute("suspended", user.isSuspended(now));
        return "me";
    }

    /** 取消预约（UC-04）。 */
    @PostMapping("/reservations/{id}/cancel")
    public String cancel(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                         @PathVariable Long id, RedirectAttributes ra) {
        try {
            int points = bookingService.cancel(user.getId(), id);
            String msg = "预约已取消。" + (points > 0 ? "因距开始不足 2 小时，记违约 " + points + " 分。" : "本次不计违约。");
            ra.addFlashAttribute("flashSuccess", msg);
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/me";
    }

    /** 到场签到（UC-08）。 */
    @PostMapping("/reservations/{id}/checkin")
    public String checkIn(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                          @PathVariable Long id,
                          @RequestParam(defaultValue = "") String code,
                          RedirectAttributes ra) {
        try {
            bookingService.checkIn(user.getId(), id, code);
            ra.addFlashAttribute("flashSuccess", "签到成功，开始使用。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/me";
    }

    /** 提前签退（UC-09）。 */
    @PostMapping("/reservations/{id}/checkout")
    public String checkOut(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                           @PathVariable Long id, RedirectAttributes ra) {
        try {
            bookingService.checkOut(user.getId(), id);
            ra.addFlashAttribute("flashSuccess", "已签退，感谢及时释放空间。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/me";
    }

    /** 退出候补（UC-06）。 */
    @PostMapping("/waitlist/{id}/leave")
    public String leaveWaitlist(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                                @PathVariable Long id, RedirectAttributes ra) {
        try {
            waitlistService.leave(user.getId(), id);
            ra.addFlashAttribute("flashSuccess", "已退出候补。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/me";
    }

    /** 确认候补机会（UC-07）。 */
    @PostMapping("/waitlist/{id}/confirm")
    public String confirmWaitlist(@RequestAttribute(AppInterceptor.ATTR_USER) User user,
                                  @PathVariable Long id, RedirectAttributes ra) {
        try {
            waitlistService.confirm(user.getId(), id);
            ra.addFlashAttribute("flashSuccess", "候补转正成功，已生成预约。");
        } catch (BizException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/me";
    }

    /** 把当前用户所有未读通知标为已读。 */
    @PostMapping("/notifications/read")
    @Transactional
    public String readNotifications(@RequestAttribute(AppInterceptor.ATTR_USER) User user) {
        notificationRepository.markAllReadByUserId(user.getId());
        return "redirect:/me";
    }

    private record SlotParam(LocalDateTime start, LocalDateTime end, int people) {
    }

    private SlotParam parseSlot(String date, String start, String end, String people) {
        try {
            LocalDate d = LocalDate.parse(date);
            LocalTime s = LocalTime.parse(start);
            LocalTime e = LocalTime.parse(end);
            int p = (people == null || people.isBlank()) ? 1 : Integer.parseInt(people);
            return new SlotParam(LocalDateTime.of(d, s), LocalDateTime.of(d, e), p);
        } catch (DateTimeParseException | NumberFormatException | NullPointerException ex) {
            throw new BizException("请完整填写日期、时间和人数");
        }
    }

    private String redirectSearch(RedirectAttributes ra, String date, String start, String end, String people) {
        ra.addAttribute("date", date);
        ra.addAttribute("start", start);
        ra.addAttribute("end", end);
        ra.addAttribute("people", people);
        return "redirect:/";
    }
}
