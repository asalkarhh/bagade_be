package com.bagade.staff.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record EmployeeDetailResponse(
        UUID employeeId,
        String fullName,
        String phone,
        String alternatePhone,
        String address,
        String designation,
        LocalDate joiningDate,
        LocalDate leavingDate,
        String monthlySalary,
        String idProofType,
        String idProofNumber,
        String emergencyContactName,
        String emergencyContactPhone,
        String notes,
        boolean active,
        LinkedUserSummary linkedUser,
        String totalApprovedLeaveDays,
        String currentMonthApprovedLeaveDays,
        String totalPaidAmount,
        String currentMonthPaidAmount,
        LocalDate lastPaymentDate,
        String lastPaymentAmount,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
