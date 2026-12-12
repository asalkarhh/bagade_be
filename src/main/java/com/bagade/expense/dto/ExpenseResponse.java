package com.bagade.expense.dto;

import com.bagade.auth.entity.UserRole;
import com.bagade.billing.entity.PaymentMode;
import com.bagade.expense.entity.ExpenseRelatedToType;

import java.time.LocalDate;
import java.util.UUID;

public record ExpenseResponse(
        UUID expenseId,
        LocalDate expenseDate,
        String category,
        String amount,
        PaymentMode paymentMode,
        String notes,
        ExpenseRelatedToType relatedToType,
        String relatedPartyName,
        UUID employeeId,
        UUID customerId,
        String createdByName,
        String createdByUsername,
        UserRole createdByRole,
        long version
) {}
