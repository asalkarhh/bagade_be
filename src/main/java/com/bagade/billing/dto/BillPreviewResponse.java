package com.bagade.billing.dto;

import java.util.List;

public record BillPreviewResponse(
        List<BillPreviewLineResponse> lines,
        String subtotal,
        String discountTotal,
        String billDiscount,
        String extraDiscount,
        String total,
        boolean canCheckout
) {
    public BillPreviewResponse(
            List<BillPreviewLineResponse> lines,
            String subtotal,
            String discountTotal,
            String total,
            boolean canCheckout) {
        this(lines, subtotal, discountTotal, "0.00", "0.00", total, canCheckout);
    }
}
