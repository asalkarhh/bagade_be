package com.bagade.reporting.dto;

import java.util.UUID;

public record TopProductPerformanceResponse(
        UUID skuId,
        String skuCode,
        String productName,
        String size,
        long unitsSold,
        String netSales,
        String grossProfit,
        boolean costComplete
) {}
