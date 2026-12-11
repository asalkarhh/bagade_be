package com.bagade.staff.dto;

import com.bagade.auth.entity.UserRole;

import java.time.Instant;
import java.util.UUID;

public record StaffUserResponse(
        UUID userId,
        String username,
        String displayName,
        UserRole role,
        boolean active,
        Instant createdAt,
        UUID employeeId,
        String employeeName
) {}
