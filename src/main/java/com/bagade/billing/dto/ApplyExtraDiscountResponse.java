package com.bagade.billing.dto;

import java.util.UUID;

public record ApplyExtraDiscountResponse(
        UUID eventId,
        UUID billId,
        long version,
        String discountTotal,
        String extraDiscount,
        String total,
        String balanceDue
) {}
