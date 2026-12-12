package com.bagade.billing.dto;

import com.bagade.catalog.validation.ValidInrPrice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record PreviewBillRequest(
        @NotEmpty(message = "At least one bill line is required")
        @Valid
        List<BillLineRequest> lines,

        @ValidInrPrice(allowNull = true)
        String billDiscount,

        @ValidInrPrice(allowNull = true)
        String extraDiscount
) {
    public PreviewBillRequest(List<BillLineRequest> lines) {
        this(lines, null, null);
    }

    public PreviewBillRequest(List<BillLineRequest> lines, String extraDiscount) {
        this(lines, null, extraDiscount);
    }
}
