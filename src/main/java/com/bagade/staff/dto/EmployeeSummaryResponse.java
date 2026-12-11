package com.bagade.staff.dto;

import java.time.LocalDate;
import java.util.UUID;

public record EmployeeSummaryResponse(
        UUID employeeId,
        String fullName,
        String phone,
        String designation,
        LocalDate joiningDate,
        LocalDate leavingDate,
        String monthlySalary,
        boolean active,
        LinkedUserSummary linkedUser,
        long version
) {}
