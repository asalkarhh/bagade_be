package com.bagade.reporting.dto;

public record BusinessOverviewPointResponse(
        String bucketKey,
        String label,
        String sales,
        String profit,
        boolean costComplete,
        String purchases,
        String expenses
) {}
