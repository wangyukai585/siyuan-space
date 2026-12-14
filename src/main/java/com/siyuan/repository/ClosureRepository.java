package com.siyuan.repository;

import com.siyuan.domain.entity.Closure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 临时停用数据访问接口。 */
public interface ClosureRepository extends JpaRepository<Closure, Long> {

    @Query("""
            SELECT c FROM Closure c
            WHERE c.space.id = :spaceId AND c.startTime < :end AND c.endTime > :start
            """)
    List<Closure> findOverlaps(@Param("spaceId") Long spaceId,
                               @Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end);

    List<Closure> findAllByOrderByStartTimeDesc();
}
