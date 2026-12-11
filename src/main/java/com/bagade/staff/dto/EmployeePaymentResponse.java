package com.bagade.staff.dto;

import com.bagade.staff.entity.EmployeePaymentMode;
import com.bagade.staff.entity.EmployeePaymentType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record EmployeePaymentResponse(
        UUID paymentId,
        UUID employeeId,
        LocalDate paymentDate,
        String amount,
        EmployeePaymentType paymentType,
        EmployeePaymentMode paymentMode,
        String salaryPeriod,
        String referenceNumber,
        String notes,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
