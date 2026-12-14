package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.domain.enums.SpaceState;
import com.siyuan.exception.BizException;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.SpaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 空间服务：学生条件查询空间（UC-02）与管理员维护空间资料（UC-12）。
 */
@Service
public class SpaceService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 查询结果的不可变值对象（Java 21 record）：一间房及其在目标时段的状态和说明。 */
    public record SpaceSearchResult(Space space, SpaceState state, String reason) {
    }

    /** 新增/修改空间表单数据载体（Java 21 record）。 */
    public record SpaceForm(String name, String campus, String building, String roomNo,
                            int capacity, String openTime, String closeTime,
                            boolean hasProjector, boolean allowDiscussion, String rules) {
    }

    private final SpaceRepository spaceRepository;
    private final ReservationRepository reservationRepository;
    private final RuleChecker ruleChecker;
    private final CommonHelper helper;
    private final BookingProperties props;
    private final AppClock clock;

    public SpaceService(SpaceRepository spaceRepository,
                        ReservationRepository reservationRepository,
                        RuleChecker ruleChecker,
                        CommonHelper helper,
                        BookingProperties props,
                        AppClock clock) {
        this.spaceRepository = spaceRepository;
        this.reservationRepository = reservationRepository;
        this.ruleChecker = ruleChecker;
        this.helper = helper;
        this.props = props;
        this.clock = clock;
    }

    /** 按条件查询空间（UC-02）。查询只读不锁房，提交预约时由 BookingService 再次在锁内校验。 */
    public List<SpaceSearchResult> search(LocalDateTime start, LocalDateTime end, int people,
                                          String campus, boolean needProjector, boolean needDiscussion) {
        LocalDateTime now = clock.now();
        ruleChecker.validateTime(start, end, now);
        if (people < 1) {
            throw new BizException("人数必须是正整数");
        }

        List<Space> candidates = spaceRepository
                .findByDeletedFalseAndActiveTrueAndCapacityGreaterThanEqualOrderByCampusAscBuildingAscRoomNoAsc(people);

        List<SpaceSearchResult> results = new ArrayList<>();
        for (Space space : candidates) {
            if (campus != null && !campus.isBlank() && !space.getCampus().equals(campus)) {
                continue;
            }
            if (needProjector && !space.isHasProjector()) {
                continue;
            }
            if (needDiscussion && !space.isAllowDiscussion()) {
                continue;
            }
            try {
                ruleChecker.validateSpaceFit(space, start, end, people);
            } catch (BizException ignored) {
                continue; // 目标时段不在该房间的开放时间内，不展示
            }

            Optional<Closure> closure = ruleChecker.findClosure(space.getId(), start, end);
            if (closure.isPresent()) {
                results.add(new SpaceSearchResult(space, SpaceState.UNAVAILABLE, "临时停用：" + closure.get().getReason()));
            } else if (!ruleChecker.roomIsOccupied(space.getId(), start, end)) {
                results.add(new SpaceSearchResult(space, SpaceState.FREE, ""));
            } else if (Duration.between(now, start).toMinutes() >= props.getOfferMinutes()) {
                results.add(new SpaceSearchResult(space, SpaceState.WAITLIST, "该时段已被占用"));
            } else {
                results.add(new SpaceSearchResult(space, SpaceState.UNAVAILABLE, "已被占用，且距开始不足 10 分钟，不能候补"));
            }
        }
        return results;
    }

    public List<String> listCampuses() {
        return spaceRepository.findDistinctCampuses();
    }

    /** 新增或修改空间（UC-12）：spaceId 为空表示新增，否则表示修改。 */
    @Transactional
    public Space save(User admin, SpaceForm form, Long spaceId) {
        String name = trim(form.name());
        String campus = trim(form.campus());
        String building = trim(form.building());
        String roomNo = trim(form.roomNo());
        if (name.isEmpty() || campus.isEmpty() || building.isEmpty() || roomNo.isEmpty()) {
            throw new BizException("名称、校区、楼宇、房间号都必须填写");
        }
        if (form.capacity() < 1) {
            throw new BizException("容量必须大于 0");
        }
        String openTime = (form.openTime() == null || form.openTime().isBlank()) ? "08:00" : form.openTime();
        String closeTime = (form.closeTime() == null || form.closeTime().isBlank()) ? "22:00" : form.closeTime();
        if (openTime.compareTo(closeTime) >= 0) {
            throw new BizException("关闭时间必须晚于开放时间");
        }

        Space space;
        String action;
        if (spaceId == null) {
            space = new Space();
            space.setCheckinCode(String.format("%06d", RANDOM.nextInt(1_000_000)));
            action = "新增空间";
        } else {
            space = getExisting(spaceId);
            action = "修改空间";
            // 修改不能破坏已有未结束预约的合法性（FR-03）
            for (Reservation r : futureReservations(space.getId())) {
                if (r.getPeople() > form.capacity()
                        || r.getStartTime().format(HH_MM).compareTo(openTime) < 0
                        || r.getEndTime().format(HH_MM).compareTo(closeTime) > 0) {
                    throw new BizException("修改会影响已有预约，请先通过“临时停用”处理相关预约后再修改");
                }
            }
        }

        space.setName(name);
        space.setCampus(campus);
        space.setBuilding(building);
        space.setRoomNo(roomNo);
        space.setCapacity(form.capacity());
        space.setOpenTime(openTime);
        space.setCloseTime(closeTime);
        space.setHasProjector(form.hasProjector());
        space.setAllowDiscussion(form.allowDiscussion());
        space.setRules(trim(form.rules()));

        Space saved = spaceRepository.save(space);
        helper.writeLog(admin.getName(), action, name + "（" + campus + " " + building + " " + roomNo + "，" + form.capacity() + " 人）");
        return saved;
    }

    /** 长期停用 / 重新启用空间。 */
    @Transactional
    public void toggleActive(User admin, Long spaceId) {
        Space space = getExisting(spaceId);
        if (space.isActive() && !futureReservations(spaceId).isEmpty()) {
            throw new BizException("该空间还有未结束的预约，请先通过“临时停用”处理");
        }
        space.setActive(!space.isActive());
        spaceRepository.save(space);
        helper.writeLog(admin.getName(), space.isActive() ? "启用空间" : "长期停用空间", space.getName());
    }

    /** 逻辑删除空间：只打删除标记，保证历史预约仍可显示房间名。 */
    @Transactional
    public void delete(User admin, Long spaceId) {
        Space space = getExisting(spaceId);
        if (!futureReservations(spaceId).isEmpty()) {
            throw new BizException("该空间还有未结束的预约，不能删除");
        }
        space.setDeleted(true);
        spaceRepository.save(space);
        helper.writeLog(admin.getName(), "删除空间", space.getName());
    }

    private Space getExisting(Long spaceId) {
        return spaceRepository.findById(spaceId)
                .filter(s -> !s.isDeleted())
                .orElseThrow(() -> new BizException("空间不存在"));
    }

    private List<Reservation> futureReservations(Long spaceId) {
        return reservationRepository.findBySpaceIdAndStatusInAndEndTimeAfter(
                spaceId, ReservationStatus.ACTIVE, clock.now());
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
