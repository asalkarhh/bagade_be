package com.bagade.staff.dto;

import com.bagade.staff.entity.LeaveStatus;
import com.bagade.staff.entity.LeaveType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateEmployeeLeaveRequest(
        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        String leaveDays,

        @NotNull(message = "Leave type is required")
        LeaveType leaveType,

        LeaveStatus status,

        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {}
