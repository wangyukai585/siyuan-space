package com.siyuan.repository;

import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** 预约数据访问接口。时间区间均为左闭右开 [start, end)，相交条件为 startTime < end AND endTime > start。 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            SELECT COUNT(r) > 0 FROM Reservation r
            WHERE r.space.id = :spaceId AND r.status IN :statuses
              AND r.startTime < :end AND r.endTime > :start
            """)
    boolean existsSpaceOverlap(@Param("spaceId") Long spaceId,
                               @Param("statuses") Collection<ReservationStatus> statuses,
                               @Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(r) > 0 FROM Reservation r
            WHERE r.user.id = :userId AND r.status IN :statuses
              AND r.startTime < :end AND r.endTime > :start
            """)
    boolean existsUserOverlap(@Param("userId") Long userId,
                              @Param("statuses") Collection<ReservationStatus> statuses,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end);

    long countByUserIdAndStatusInAndEndTimeAfter(Long userId, Collection<ReservationStatus> statuses, LocalDateTime now);

    @Query("""
            SELECT r FROM Reservation r
            WHERE r.space.id = :spaceId AND r.status IN :statuses
              AND r.startTime < :end AND r.endTime > :start
            ORDER BY r.startTime ASC
            """)
    List<Reservation> findSpaceOverlaps(@Param("spaceId") Long spaceId,
                                        @Param("statuses") Collection<ReservationStatus> statuses,
                                        @Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);

    List<Reservation> findBySpaceIdAndStatusInAndEndTimeAfter(Long spaceId, Collection<ReservationStatus> statuses, LocalDateTime now);

    List<Reservation> findByStatusAndStartTimeBefore(ReservationStatus status, LocalDateTime deadlinePassed);

    List<Reservation> findByStatusAndEndTimeLessThanEqual(ReservationStatus status, LocalDateTime now);

    List<Reservation> findByUserIdOrderByStartTimeDesc(Long userId);

    List<Reservation> findByStartTimeBetweenOrderByStartTimeAsc(LocalDateTime dayStart, LocalDateTime dayEnd);
}
