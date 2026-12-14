package com.siyuan.service;

import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import com.siyuan.repository.ClosureRepository;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * 共用业务规则检查器（只读不写）。
 *
 * <p>预约（BookingService）、候补（WaitlistService）和查询（SpaceService）都要执行
 * 相同的规则判断：时段合法性、房间容量与开放时间、是否停用、是否被占用、本人冲突、配额上限。
 * 把它们集中到一个组件，避免同一条规则在多处重复编写而出现口径不一致。
 */
@Component
public class RuleChecker {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingProperties props;
    private final ClosureRepository closureRepository;
    private final ReservationRepository reservationRepository;
    private final WaitlistEntryRepository waitlistRepository;

    public RuleChecker(BookingProperties props,
                       ClosureRepository closureRepository,
                       ReservationRepository reservationRepository,
                       WaitlistEntryRepository waitlistRepository) {
        this.props = props;
        this.closureRepository = closureRepository;
        this.reservationRepository = reservationRepository;
        this.waitlistRepository = waitlistRepository;
    }

    /** 检查时段本身是否合法（BR-02），与具体哪间房无关。 */
    public void validateTime(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        if (start == null || end == null) {
            throw new BizException("请完整填写日期和时间");
        }
        // 开始和结束时间必须落在整点或半点上
        for (LocalDateTime t : new LocalDateTime[]{start, end}) {
            if (t.getMinute() % props.getSlotMinutes() != 0 || t.getSecond() != 0) {
                throw new BizException("开始和结束时间必须是整点或半点");
            }
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new BizException("预约不能跨天");
        }
        long minutes = Duration.between(start, end).toMinutes();
        if (minutes < props.getMinDurationMinutes()) {
            throw new BizException("结束时间必须晚于开始时间，且至少预约 30 分钟");
        }
        if (minutes > props.getMaxDurationMinutes()) {
            throw new BizException("单次预约最长 4 小时");
        }
        if (start.isBefore(now)) {
            throw new BizException("开始时间已经过去，请选择之后的时段");
        }
        if (!start.isBefore(now.plusDays(props.getMaxAdvanceDays()))) {
            throw new BizException("最多只能提前 " + props.getMaxAdvanceDays() + " 天预约");
        }
    }

    /** 检查这间房能否满足人数与开放时间（BR-01）。 */
    public void validateSpaceFit(Space space, LocalDateTime start, LocalDateTime end, int people) {
        if (people < 1) {
            throw new BizException("人数必须是正整数");
        }
        if (people > space.getCapacity()) {
            throw new BizException("人数超过该空间容量（最多 " + space.getCapacity() + " 人）");
        }
        // openTime / closeTime 都是 "HH:MM" 格式，直接按字典序比较即可
        String startHm = start.format(HH_MM);
        String endHm = end.format(HH_MM);
        if (startHm.compareTo(space.getOpenTime()) < 0 || endHm.compareTo(space.getCloseTime()) > 0) {
            throw new BizException("该空间开放时间为 " + space.getOpenTime() + "~" + space.getCloseTime());
        }
    }

    /** 提交预约/候补时的完整合法性检查（时段合法 + 空间匹配）。 */
    public void validateSlot(Space space, LocalDateTime start, LocalDateTime end, int people, LocalDateTime now) {
        validateTime(start, end, now);
        validateSpaceFit(space, start, end, people);
    }

    /** 查询空间在该时段是否有相交的临时停用记录。 */
    public Optional<Closure> findClosure(Long spaceId, LocalDateTime start, LocalDateTime end) {
        return closureRepository.findOverlaps(spaceId, start, end).stream().findFirst();
    }

    /**
     * 判断空间在该时段是否已被占用（BR-04）。
     *
     * <p>“占用”有两种来源：
     *   1. 有效预约（已确认 / 使用中）；
     *   2. 待确认的候补（OFFERED）——系统正在 10 分钟确认期内替候补者占住房间，防止被他人抢走。
     * ignoreEntryId：候补者确认自己的机会时忽略自己那条记录，避免“自己挡住自己”。
     */
    public boolean roomIsOccupied(Long spaceId, LocalDateTime start, LocalDateTime end, Long ignoreEntryId) {
        if (reservationRepository.existsSpaceOverlap(spaceId, ReservationStatus.ACTIVE, start, end)) {
            return true;
        }
        return waitlistRepository.existsSpaceOverlap(spaceId, WaitlistStatus.OFFERED, start, end, ignoreEntryId);
    }

    public boolean roomIsOccupied(Long spaceId, LocalDateTime start, LocalDateTime end) {
        return roomIsOccupied(spaceId, start, end, null);
    }

    /** 判断学生本人在该时段是否已有其他有效预约或未结束候补（BR-03）。 */
    public boolean userHasConflict(Long userId, LocalDateTime start, LocalDateTime end, Long ignoreEntryId) {
        if (reservationRepository.existsUserOverlap(userId, ReservationStatus.ACTIVE, start, end)) {
            return true;
        }
        return waitlistRepository.existsUserOverlap(userId, WaitlistStatus.PENDING, start, end, ignoreEntryId);
    }

    public boolean userHasConflict(Long userId, LocalDateTime start, LocalDateTime end) {
        return userHasConflict(userId, start, end, null);
    }

    /** 判断学生有效预约配额是否已满（BR-03：最多同时持有 3 个未结束的有效预约）。 */
    public boolean quotaIsFull(Long userId, LocalDateTime now) {
        long count = reservationRepository.countByUserIdAndStatusInAndEndTimeAfter(
                userId, ReservationStatus.ACTIVE, now);
        return count >= props.getMaxActiveReservations();
    }
}
