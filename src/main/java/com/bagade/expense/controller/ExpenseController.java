package com.bagade.expense.controller;

import com.bagade.auth.entity.UserRole;
import com.bagade.auth.security.AppUserPrincipal;
import com.bagade.common.dto.PagedResponse;
import com.bagade.expense.dto.CreateExpenseRequest;
import com.bagade.expense.dto.ExpenseDailySummaryResponse;
import com.bagade.expense.dto.ExpenseResponse;
import com.bagade.expense.dto.UpdateExpenseRequest;
import com.bagade.expense.entity.ExpenseRelatedToType;
import com.bagade.expense.service.ExpenseService;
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
@RequestMapping("/api/v1/expenses")
@PreAuthorize("hasAnyRole('OWNER', 'WORKER')")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ExpenseResponse>> listExpenses(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) ExpenseRelatedToType relatedToType,
            @RequestParam(required = false) UUID createdBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        return ResponseEntity.ok(
                expenseService.listExpenses(from, to, category, relatedToType, createdBy, isOwner, page, size)
        );
    }

    @GetMapping("/summary")
    public ResponseEntity<ExpenseDailySummaryResponse> getDailySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(expenseService.getDailySummary(date));
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> createExpense(
            @Valid @RequestBody CreateExpenseRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        ExpenseResponse created = expenseService.createExpense(request, principal.getId(), isOwner);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateExpenseRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        boolean isOwner = principal != null && principal.getRole() == UserRole.OWNER;
        return ResponseEntity.ok(expenseService.updateExpense(id, request, isOwner));
    }
}
