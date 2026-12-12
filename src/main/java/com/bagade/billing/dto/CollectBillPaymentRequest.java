package com.bagade.billing.dto;

import com.bagade.billing.entity.PaymentMode;
import com.bagade.catalog.validation.ValidInrPrice;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CollectBillPaymentRequest(
        @NotNull(message = "Expected version is required")
        @Min(value = 0, message = "Expected version must be 0 or greater")
        Long expectedVersion,

        @NotNull(message = "Payment mode is required")
        PaymentMode mode,

        @ValidInrPrice(allowNull = false)
        String amount,

        @Size(max = 150, message = "Payment reference must not exceed 150 characters")
        String reference,

        @ValidInrPrice(allowNull = true)
        String extraDiscount,

        @Size(max = 500, message = "Extra discount reason must not exceed 500 characters")
        String extraDiscountReason
) {
    public CollectBillPaymentRequest(
            Long expectedVersion,
            PaymentMode mode,
            String amount,
            String reference) {
        this(expectedVersion, mode, amount, reference, null, null);
    }
}
