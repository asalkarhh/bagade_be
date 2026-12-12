package com.bagade.catalog.repository;

import java.math.BigDecimal;
import java.util.UUID;

public record SkuQueryRow(
        UUID skuId,
        UUID productId,
        String productName,
        String brand,
        String categoryName,
        String size,
        String skuCode,
        BigDecimal defaultSellingPrice,
        boolean active,
        long version
) {}
