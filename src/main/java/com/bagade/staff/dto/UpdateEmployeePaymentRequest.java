package com.bagade.staff.dto;

import com.bagade.staff.entity.EmployeePaymentMode;
import com.bagade.staff.entity.EmployeePaymentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateEmployeePaymentRequest(
        @NotNull(message = "expectedVersion is required")
        Long expectedVersion,

        LocalDate paymentDate,

        String amount,

        EmployeePaymentType paymentType,

        EmployeePaymentMode paymentMode,

        @Size(max = 50, message = "Salary period must not exceed 50 characters")
        String salaryPeriod,

        @Size(max = 100, message = "Reference number must not exceed 100 characters")
        String referenceNumber,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {}
