package com.bagade.staff.repository;

import com.bagade.staff.entity.EmployeeLeave;
import com.bagade.staff.entity.LeaveStatus;
import com.bagade.staff.entity.LeaveType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmployeeLeaveRepository extends JpaRepository<EmployeeLeave, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM EmployeeLeave l WHERE l.id = :id AND l.employeeId = :employeeId")
    Optional<EmployeeLeave> findByIdAndEmployeeIdForUpdate(
            @Param("id") UUID id,
            @Param("employeeId") UUID employeeId
    );

    @Query("""
            SELECT l FROM EmployeeLeave l
            WHERE l.employeeId = :employeeId
              AND (:from IS NULL OR l.endDate >= :from)
              AND (:to IS NULL OR l.startDate <= :to)
              AND (:leaveType IS NULL OR l.leaveType = :leaveType)
              AND (:status IS NULL OR l.status = :status)
            ORDER BY l.startDate DESC, l.createdAt DESC, l.id DESC
            """)
    Page<EmployeeLeave> searchLeaves(
            @Param("employeeId") UUID employeeId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("leaveType") LeaveType leaveType,
            @Param("status") LeaveStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(l.leaveDays), 0)
            FROM EmployeeLeave l
            WHERE l.employeeId = :employeeId
              AND l.status = com.bagade.staff.entity.LeaveStatus.APPROVED
            """)
    BigDecimal sumApprovedLeaveDays(@Param("employeeId") UUID employeeId);

    @Query("""
            SELECT COALESCE(SUM(l.leaveDays), 0)
            FROM EmployeeLeave l
            WHERE l.employeeId = :employeeId
              AND l.status = com.bagade.staff.entity.LeaveStatus.APPROVED
              AND l.startDate >= :monthStart
              AND l.startDate <= :monthEnd
            """)
    BigDecimal sumApprovedLeaveDaysInRange(
            @Param("employeeId") UUID employeeId,
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd
    );
}
