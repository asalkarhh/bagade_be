package com.bagade.billing.dto;

import com.bagade.catalog.validation.ValidInrPrice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record CreateBillRequest(
        @NotEmpty(message = "At least one bill line is required")
        @Valid
        List<BillLineRequest> lines,

        @ValidInrPrice(allowNull = false)
        String expectedTotal,

        UUID customerId,

        @Valid
        List<BillPaymentRequest> payments,

        Boolean exchangeAllowed,

        @ValidInrPrice(allowNull = true)
        String billDiscount,

        @ValidInrPrice(allowNull = true)
        String extraDiscount
) {
    public CreateBillRequest(
            List<BillLineRequest> lines,
            String expectedTotal,
            UUID customerId,
            List<BillPaymentRequest> payments) {
        this(lines, expectedTotal, customerId, payments, Boolean.FALSE, null, null);
    }

    public CreateBillRequest(
            List<BillLineRequest> lines,
            String expectedTotal,
            UUID customerId,
            List<BillPaymentRequest> payments,
            Boolean exchangeAllowed) {
        this(lines, expectedTotal, customerId, payments, exchangeAllowed, null, null);
    }

    public CreateBillRequest(
            List<BillLineRequest> lines,
            String expectedTotal,
            UUID customerId,
            List<BillPaymentRequest> payments,
            Boolean exchangeAllowed,
            String extraDiscount) {
        this(lines, expectedTotal, customerId, payments, exchangeAllowed, null, extraDiscount);
    }

    public boolean isExchangeAllowed() {
        return Boolean.TRUE.equals(exchangeAllowed);
    }
}
