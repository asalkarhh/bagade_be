package com.bagade.billing.dto;

import com.bagade.catalog.validation.ValidInrPrice;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplyExtraDiscountRequest(
        @NotNull(message = "Expected version is required")
        @Min(value = 0, message = "Expected version must be 0 or greater")
        Long expectedVersion,

        @ValidInrPrice(allowNull = false)
        String amount,

        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {}
