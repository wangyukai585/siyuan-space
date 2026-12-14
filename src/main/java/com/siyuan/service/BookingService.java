package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.exception.BizException;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.SpaceRepository;
import com.siyuan.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 预约服务：创建预约、取消预约、到场签到、提前签退。
 *
 * <p>这是系统最核心的业务类，对应用例 UC-03、UC-04、UC-08、UC-09。
 * 并发控制亮点（NFR-02）：所有会改变房间占用状态的写操作，都在 @Transactional 事务开始时
 * 通过 spaceRepository.findByIdForUpdate(spaceId) 对目标空间加行级悲观写锁，
 * 把“查空闲 + 写预约”合并为数据库层的不可分割操作，既防止并发重复预约，又不阻塞其他房间。
 */
@Service
public class BookingService {

    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final RuleChecker ruleChecker;
    private final CreditService creditService;
    private final WaitlistService waitlistService;
    private final CommonHelper helper;
    private final BookingProperties props;
    private final AppClock clock;

    public BookingService(SpaceRepository spaceRepository,
                          UserRepository userRepository,
                          ReservationRepository reservationRepository,
                          RuleChecker ruleChecker,
                          CreditService creditService,
                          WaitlistService waitlistService,
                          CommonHelper helper,
                          BookingProperties props,
                          AppClock clock) {
        this.spaceRepository = spaceRepository;
        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.ruleChecker = ruleChecker;
        this.creditService = creditService;
        this.waitlistService = waitlistService;
        this.helper = helper;
        this.props = props;
        this.clock = clock;
    }

    /**
     * 创建预约（UC-03）。
     * 页面上看到的“可预约”只是查询那一刻的快照，提交时必须在悲观锁内重新校验全部规则。
     */
    @Transactional
    public Reservation create(Long userId, Long spaceId, LocalDateTime start, LocalDateTime end, int people) {
        LocalDateTime now = clock.now();
        // 1. 先对目标空间加悲观写锁（SELECT ... FOR UPDATE），串行化同房间并发请求
        Space space = spaceRepository.findByIdForUpdate(spaceId)
                .filter(s -> !s.isDeleted() && s.isActive())
                .orElseThrow(() -> new BizException("该空间不存在或已停用"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException("用户不存在"));

        // 2. 时段与空间匹配检查
        ruleChecker.validateSlot(space, start, end, people, now);

        // 3. 本人资格检查：暂停期、配额上限、本人时间冲突
        if (user.isSuspended(now)) {
            throw new BizException("预约资格已暂停至 " + user.getSuspendedUntil().format(CommonHelper.FMT_MD_HM));
        }
        if (ruleChecker.quotaIsFull(userId, now)) {
            throw new BizException("有效预约已达 " + props.getMaxActiveReservations() + " 个上限");
        }
        if (ruleChecker.userHasConflict(userId, start, end)) {
            throw new BizException("你在该时段已有预约或候补");
        }

        // 4. 房间可用性检查：未临时停用、未被他人占用
        Optional<Closure> closure = ruleChecker.findClosure(spaceId, start, end);
        if (closure.isPresent()) {
            throw new BizException("该时段空间临时停用：" + closure.get().getReason());
        }
        if (ruleChecker.roomIsOccupied(spaceId, start, end)) {
            throw new BizException("该时段已被占用，可以加入候补");
        }

        // 5. 全部通过，预约自动确认（无需审批，BR-10）
        Reservation reservation = reservationRepository.save(
                new Reservation(user, space, start, end, people, now));
        String slot = helper.fmtSlot(start, end);
        helper.notifyUser(userId, "预约成功：" + space.getName() + " " + slot + "，请在开始前后按时签到");
        helper.writeLog(user.getName(), "创建预约", space.getName() + " " + slot + " " + people + "人");
        return reservation;
    }

    /**
     * 学生取消自己的预约（UC-04），返回本次记的违约分（0 或 1）。
     * 在同一事务内完成三件事：改状态 → 视情况记分 → 触发候补递补。
     */
    @Transactional
    public int cancel(Long userId, Long reservationId) {
        LocalDateTime now = clock.now();
        Reservation reservation = getOwnReservation(userId, reservationId);
        // 锁定对应空间，保证取消释放与候补递补之间没有并发空档
        spaceRepository.findByIdForUpdate(reservation.getSpace().getId());

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BizException("该预约" + reservation.getStatus().getLabel() + "，不能取消");
        }
        if (!now.isBefore(reservation.getStartTime())) {
            throw new BizException("预约已开始，不能取消");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCheckoutAt(now);
        reservationRepository.saveAndFlush(reservation);

        // 距开始至少 2 小时免费取消；不足 2 小时记 1 分（BR-05）
        int points = 0;
        long secondsLeft = Duration.between(now, reservation.getStartTime()).toSeconds();
        if (secondsLeft < props.getFreeCancelHours() * 3600L) {
            points = props.getLateCancelPoints();
            creditService.addPenalty(reservation.getUser(), reservation, "迟取消", points);
        }

        String slot = helper.fmtSlot(reservation.getStartTime(), reservation.getEndTime());
        helper.notifyUser(userId, "已取消预约：" + reservation.getSpace().getName() + " " + slot);
        helper.writeLog(reservation.getUser().getName(), "取消预约",
                reservation.getSpace().getName() + " " + slot + "，记 " + points + " 分");

        // 房间已空出，尝试给候补队列递补
        waitlistService.allocate(reservation.getSpace().getId());
        return points;
    }

    /**
     * 到场签到（UC-08）。
     * 需同时满足：本人的“已确认”预约、签到码匹配、当前时间在闭区间 [开始前 10 分钟, 开始后 15 分钟] 内。
     */
    @Transactional
    public void checkIn(Long userId, Long reservationId, String code) {
        LocalDateTime now = clock.now();
        Reservation reservation = getOwnReservation(userId, reservationId);
        if (reservation.getStatus() == ReservationStatus.IN_USE) {
            throw new BizException("已经签到过了");
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BizException("该预约" + reservation.getStatus().getLabel() + "，不能签到");
        }
        String trimmedCode = code == null ? "" : code.trim();
        if (!trimmedCode.equals(reservation.getSpace().getCheckinCode())) {
            throw new BizException("签到码不正确，请核对房间门口的签到码");
        }

        LocalDateTime open = reservation.checkinOpen(props.getCheckinBeforeMinutes());
        LocalDateTime deadline = reservation.checkinDeadline(props.getCheckinAfterMinutes());
        if (now.isBefore(open)) {
            throw new BizException("还没到签到时间，" + open.format(CommonHelper.FMT_HM) + " 起可以签到");
        }
        if (now.isAfter(deadline)) {
            throw new BizException("已超过签到截止时间");
        }

        reservation.setStatus(ReservationStatus.IN_USE);
        reservation.setCheckinAt(now);
        reservationRepository.save(reservation);
        helper.writeLog(reservation.getUser().getName(), "签到",
                reservation.getSpace().getName() + " " + helper.fmtSlot(reservation.getStartTime(), reservation.getEndTime()));
    }

    /** 提前签退（UC-09）：释放剩余时段并尝试候补递补。 */
    @Transactional
    public void checkOut(Long userId, Long reservationId) {
        LocalDateTime now = clock.now();
        Reservation reservation = getOwnReservation(userId, reservationId);
        spaceRepository.findByIdForUpdate(reservation.getSpace().getId());

        if (reservation.getStatus() != ReservationStatus.IN_USE) {
            throw new BizException("只有使用中的预约才能签退");
        }
        reservation.setStatus(ReservationStatus.COMPLETED);
        reservation.setCheckoutAt(now);
        reservationRepository.saveAndFlush(reservation);
        helper.writeLog(reservation.getUser().getName(), "签退",
                reservation.getSpace().getName() + " " + helper.fmtSlot(reservation.getStartTime(), reservation.getEndTime()));

        waitlistService.allocate(reservation.getSpace().getId());
    }

    /** 按编号取预约并校验归属权，防止越权操作他人预约（FR-02）。 */
    private Reservation getOwnReservation(Long userId, Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId).orElse(null);
        if (reservation == null || !reservation.getUser().getId().equals(userId)) {
            throw new BizException("预约不存在");
        }
        return reservation;
    }
}
