package com.bagade.expense.dto;

import com.bagade.billing.entity.PaymentMode;
import com.bagade.catalog.validation.ValidInrPrice;
import com.bagade.expense.entity.ExpenseRelatedToType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record UpdateExpenseRequest(
        @NotNull(message = "Expected version is required")
        @Min(value = 0, message = "Expected version must be 0 or greater")
        Long expectedVersion,

        LocalDate expenseDate,

        @Size(max = 100, message = "Category must not exceed 100 characters")
        String category,

        @ValidInrPrice(allowNull = true)
        String amount,

        PaymentMode paymentMode,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes,

        ExpenseRelatedToType relatedToType,

        @Size(max = 150, message = "Related person name must not exceed 150 characters")
        String relatedPartyName,

        UUID employeeId,

        UUID customerId
) {
    public UpdateExpenseRequest(
            Long expectedVersion,
            LocalDate expenseDate,
            String category,
            String amount,
            PaymentMode paymentMode,
            String notes) {
        this(expectedVersion, expenseDate, category, amount, paymentMode, notes, null, null, null, null);
    }
}
