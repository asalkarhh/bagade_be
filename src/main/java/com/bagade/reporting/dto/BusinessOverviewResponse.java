package com.bagade.reporting.dto;

import java.time.LocalDate;
import java.util.List;

public record BusinessOverviewResponse(
        LocalDate from,
        LocalDate to,
        LocalDate previousFrom,
        LocalDate previousTo,
        String totalSales,
        String totalCogs,
        String grossProfit,
        boolean costComplete,
        String totalPurchases,
        String totalExpenses,
        String netProfit,
        long billsCount,
        long netUnitsSold,
        String averageBillValue,
        String grossMarginPercent,
        String netMarginPercent,
        String cashNetCollected,
        String upiNetCollected,
        String previousSales,
        String salesGrowthPercent,
        String previousProfit,
        String profitGrowthPercent,
        String previousPurchases,
        String purchasesGrowthPercent,
        String previousExpenses,
        String expensesGrowthPercent,
        List<BusinessOverviewPointResponse> trend,
        List<ExpenseBreakdownItemResponse> expenseBreakdown,
        List<TopProductPerformanceResponse> topProducts
) {}
