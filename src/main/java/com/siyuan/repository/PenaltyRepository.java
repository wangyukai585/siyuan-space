package com.siyuan.repository;

import com.siyuan.domain.entity.Penalty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

/** 违约记录数据访问接口。 */
public interface PenaltyRepository extends JpaRepository<Penalty, Long> {

    List<Penalty> findByUserIdAndRevokedFalseAndCreatedAtAfter(Long userId, LocalDateTime since);

    List<Penalty> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Penalty> findAllByOrderByCreatedAtDesc();
}
