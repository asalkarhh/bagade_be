package com.bagade.reporting.dto;

public record ExpenseBreakdownItemResponse(
        String category,
        String amount,
        String sharePercent
) {}
