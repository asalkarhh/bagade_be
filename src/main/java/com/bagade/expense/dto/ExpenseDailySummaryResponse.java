package com.bagade.expense.dto;

import java.time.LocalDate;

public record ExpenseDailySummaryResponse(
        LocalDate date,
        String totalAmount,
        String shopAmount,
        String staffAmount,
        String customerAmount,
        long entryCount
) {}
