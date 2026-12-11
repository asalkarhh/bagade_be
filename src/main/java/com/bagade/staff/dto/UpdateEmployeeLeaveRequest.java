package com.bagade.staff.dto;

import com.bagade.staff.entity.LeaveStatus;
import com.bagade.staff.entity.LeaveType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateEmployeeLeaveRequest(
        @NotNull(message = "expectedVersion is required")
        Long expectedVersion,

        LocalDate startDate,

        LocalDate endDate,

        String leaveDays,

        LeaveType leaveType,

        LeaveStatus status,

        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {}
