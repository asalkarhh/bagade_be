package com.bagade.staff.dto;

import com.bagade.auth.entity.UserRole;

import java.util.UUID;

public record LinkedUserSummary(
        UUID userId,
        String username,
        String displayName,
        UserRole role,
        boolean active
) {}
