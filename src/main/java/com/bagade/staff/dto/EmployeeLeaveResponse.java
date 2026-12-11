package com.bagade.staff.dto;

import com.bagade.staff.entity.LeaveStatus;
import com.bagade.staff.entity.LeaveType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record EmployeeLeaveResponse(
        UUID leaveId,
        UUID employeeId,
        LocalDate startDate,
        LocalDate endDate,
        String leaveDays,
        LeaveType leaveType,
        LeaveStatus status,
        String reason,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
