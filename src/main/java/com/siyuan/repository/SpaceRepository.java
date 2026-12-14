package com.siyuan.repository;

import com.siyuan.domain.entity.Space;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 学习空间数据访问接口。
 *
 * <p>核心并发机制：findByIdForUpdate 使用 JPA 悲观写锁（底层 SQL 为 SELECT ... FOR UPDATE），
 * 只锁定当前操作涉及的这一间空间。
 * 好处：
 *   1. 同一间房的并发预约/候补确认会被数据库串行化，彻底防止“一房两订”；
 *   2. 不同房间的预约互不阻塞，并发吞吐量远高于单进程全局锁；
 *   3. 锁在数据库层，多实例部署时同样有效。
 */
public interface SpaceRepository extends JpaRepository<Space, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Space s WHERE s.id = :id")
    Optional<Space> findByIdForUpdate(@Param("id") Long id);

    List<Space> findByDeletedFalseOrderByCampusAscBuildingAscRoomNoAsc();

    List<Space> findByDeletedFalseOrderByNameAsc();

    List<Space> findByDeletedFalseAndActiveTrueAndCapacityGreaterThanEqualOrderByCampusAscBuildingAscRoomNoAsc(int capacity);

    @Query("SELECT DISTINCT s.campus FROM Space s WHERE s.deleted = false ORDER BY s.campus")
    List<String> findDistinctCampuses();
}
