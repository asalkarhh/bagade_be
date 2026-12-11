package com.bagade.staff.controller;

import com.bagade.staff.dto.CreateStaffUserRequest;
import com.bagade.staff.dto.ResetStaffPasswordRequest;
import com.bagade.staff.dto.StaffUserResponse;
import com.bagade.staff.dto.UpdateStaffUserRequest;
import com.bagade.staff.service.StaffUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff/users")
@PreAuthorize("hasRole('OWNER')")
public class StaffUserController {

    private final StaffUserService staffUserService;

    public StaffUserController(StaffUserService staffUserService) {
        this.staffUserService = staffUserService;
    }

    @GetMapping
    public ResponseEntity<List<StaffUserResponse>> listUsers() {
        return ResponseEntity.ok(staffUserService.listUsers());
    }

    @PostMapping
    public ResponseEntity<StaffUserResponse> createStaffUser(
            @Valid @RequestBody CreateStaffUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffUserService.createStaffUser(request));
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<StaffUserResponse> updateStaffUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateStaffUserRequest request) {
        return ResponseEntity.ok(staffUserService.updateStaffUser(userId, request));
    }

    @PostMapping("/{userId}/reset-password")
    public ResponseEntity<StaffUserResponse> resetPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody ResetStaffPasswordRequest request) {
        return ResponseEntity.ok(staffUserService.resetPassword(userId, request));
    }
}
