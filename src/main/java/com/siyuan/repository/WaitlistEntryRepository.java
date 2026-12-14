package com.siyuan.repository;

import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.WaitlistStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** 候补记录数据访问接口。 */
public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {

    @Query("""
            SELECT COUNT(w) > 0 FROM WaitlistEntry w
            WHERE w.space.id = :spaceId AND w.status = :status
              AND w.startTime < :end AND w.endTime > :start
              AND (:ignoreId IS NULL OR w.id <> :ignoreId)
            """)
    boolean existsSpaceOverlap(@Param("spaceId") Long spaceId,
                               @Param("status") WaitlistStatus status,
                               @Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end,
                               @Param("ignoreId") Long ignoreId);

    @Query("""
            SELECT COUNT(w) > 0 FROM WaitlistEntry w
            WHERE w.user.id = :userId AND w.status IN :statuses
              AND w.startTime < :end AND w.endTime > :start
              AND (:ignoreId IS NULL OR w.id <> :ignoreId)
            """)
    boolean existsUserOverlap(@Param("userId") Long userId,
                              @Param("statuses") Collection<WaitlistStatus> statuses,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end,
                              @Param("ignoreId") Long ignoreId);

    List<WaitlistEntry> findBySpaceIdAndStatusOrderByJoinedAtAscIdAsc(Long spaceId, WaitlistStatus status);

    List<WaitlistEntry> findByStatusAndOfferUntilLessThanEqual(WaitlistStatus status, LocalDateTime now);

    List<WaitlistEntry> findByStatusAndStartTimeLessThanEqual(WaitlistStatus status, LocalDateTime now);

    List<WaitlistEntry> findByUserIdAndStatusIn(Long userId, Collection<WaitlistStatus> statuses);

    @Query("""
            SELECT w FROM WaitlistEntry w
            WHERE w.space.id = :spaceId AND w.status IN :statuses
              AND w.startTime < :end AND w.endTime > :start
            """)
    List<WaitlistEntry> findSpaceOverlaps(@Param("spaceId") Long spaceId,
                                          @Param("statuses") Collection<WaitlistStatus> statuses,
                                          @Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end);

    List<WaitlistEntry> findTop10ByUserIdOrderByJoinedAtDesc(Long userId);

    List<WaitlistEntry> findByStartTimeBetweenOrderByJoinedAtAsc(LocalDateTime dayStart, LocalDateTime dayEnd);
}
