package com.siyuan.repository;

import com.siyuan.domain.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 操作日志数据访问接口（只增不改、不删）。 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findTop100ByOrderByIdDesc();
}
