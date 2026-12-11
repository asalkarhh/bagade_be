package com.bagade.staff.repository;

import com.bagade.staff.entity.EmployeePayment;
import com.bagade.staff.entity.EmployeePaymentType;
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
public interface EmployeePaymentRepository extends JpaRepository<EmployeePayment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM EmployeePayment p WHERE p.id = :id AND p.employeeId = :employeeId")
    Optional<EmployeePayment> findByIdAndEmployeeIdForUpdate(
            @Param("id") UUID id,
            @Param("employeeId") UUID employeeId
    );

    @Query("""
            SELECT p FROM EmployeePayment p
            WHERE p.employeeId = :employeeId
              AND (:from IS NULL OR p.paymentDate >= :from)
              AND (:to IS NULL OR p.paymentDate <= :to)
              AND (:paymentType IS NULL OR p.paymentType = :paymentType)
            ORDER BY p.paymentDate DESC, p.createdAt DESC, p.id DESC
            """)
    Page<EmployeePayment> searchPayments(
            @Param("employeeId") UUID employeeId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("paymentType") EmployeePaymentType paymentType,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM EmployeePayment p
            WHERE p.employeeId = :employeeId
            """)
    BigDecimal sumTotalPaid(@Param("employeeId") UUID employeeId);

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM EmployeePayment p
            WHERE p.employeeId = :employeeId
              AND p.paymentDate >= :monthStart
              AND p.paymentDate <= :monthEnd
            """)
    BigDecimal sumPaidInRange(
            @Param("employeeId") UUID employeeId,
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd
    );

    Optional<EmployeePayment> findTopByEmployeeIdOrderByPaymentDateDescCreatedAtDescIdDesc(UUID employeeId);
}
