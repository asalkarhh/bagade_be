package com.bagade.staff.controller;

import com.bagade.auth.security.AppUserPrincipal;
import com.bagade.common.dto.PagedResponse;
import com.bagade.staff.dto.*;
import com.bagade.staff.entity.EmployeePaymentType;
import com.bagade.staff.entity.LeaveStatus;
import com.bagade.staff.entity.LeaveType;
import com.bagade.staff.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff/employees")
@PreAuthorize("hasRole('OWNER')")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<EmployeeSummaryResponse>> listEmployees(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(employeeService.listEmployees(search, active, page, size));
    }

    @PostMapping
    public ResponseEntity<EmployeeDetailResponse> createEmployee(
            @Valid @RequestBody CreateEmployeeRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeeService.createEmployee(request, principal.getId()));
    }

    @GetMapping("/{employeeId}")
    public ResponseEntity<EmployeeDetailResponse> getEmployee(@PathVariable UUID employeeId) {
        return ResponseEntity.ok(employeeService.getEmployee(employeeId));
    }

    @PatchMapping("/{employeeId}")
    public ResponseEntity<EmployeeDetailResponse> updateEmployee(
            @PathVariable UUID employeeId,
            @Valid @RequestBody UpdateEmployeeRequest request) {
        return ResponseEntity.ok(employeeService.updateEmployee(employeeId, request));
    }

    @GetMapping("/{employeeId}/leaves")
    public ResponseEntity<PagedResponse<EmployeeLeaveResponse>> listLeaves(
            @PathVariable UUID employeeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) LeaveType leaveType,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(employeeService.listLeaves(employeeId, from, to, leaveType, status, page, size));
    }

    @PostMapping("/{employeeId}/leaves")
    public ResponseEntity<EmployeeLeaveResponse> createLeave(
            @PathVariable UUID employeeId,
            @Valid @RequestBody CreateEmployeeLeaveRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeeService.createLeave(employeeId, request, principal.getId()));
    }

    @PatchMapping("/{employeeId}/leaves/{leaveId}")
    public ResponseEntity<EmployeeLeaveResponse> updateLeave(
            @PathVariable UUID employeeId,
            @PathVariable UUID leaveId,
            @Valid @RequestBody UpdateEmployeeLeaveRequest request) {
        return ResponseEntity.ok(employeeService.updateLeave(employeeId, leaveId, request));
    }

    @DeleteMapping("/{employeeId}/leaves/{leaveId}")
    public ResponseEntity<Void> deleteLeave(
            @PathVariable UUID employeeId,
            @PathVariable UUID leaveId) {
        employeeService.deleteLeave(employeeId, leaveId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{employeeId}/payments")
    public ResponseEntity<PagedResponse<EmployeePaymentResponse>> listPayments(
            @PathVariable UUID employeeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) EmployeePaymentType paymentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(employeeService.listPayments(employeeId, from, to, paymentType, page, size));
    }

    @PostMapping("/{employeeId}/payments")
    public ResponseEntity<EmployeePaymentResponse> createPayment(
            @PathVariable UUID employeeId,
            @Valid @RequestBody CreateEmployeePaymentRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeeService.createPayment(employeeId, request, principal.getId()));
    }

    @PatchMapping("/{employeeId}/payments/{paymentId}")
    public ResponseEntity<EmployeePaymentResponse> updatePayment(
            @PathVariable UUID employeeId,
            @PathVariable UUID paymentId,
            @Valid @RequestBody UpdateEmployeePaymentRequest request) {
        return ResponseEntity.ok(employeeService.updatePayment(employeeId, paymentId, request));
    }

    @DeleteMapping("/{employeeId}/payments/{paymentId}")
    public ResponseEntity<Void> deletePayment(
            @PathVariable UUID employeeId,
            @PathVariable UUID paymentId) {
        employeeService.deletePayment(employeeId, paymentId);
        return ResponseEntity.noContent().build();
    }
}
