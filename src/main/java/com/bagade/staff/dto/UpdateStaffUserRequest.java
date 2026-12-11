package com.bagade.staff.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateStaffUserRequest(
        @Size(max = 150, message = "Display name must not exceed 150 characters")
        String displayName,

        Boolean active,

        UUID employeeId,

        Boolean clearEmployeeLink
) {}
