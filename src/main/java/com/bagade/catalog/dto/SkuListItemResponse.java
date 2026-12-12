package com.bagade.catalog.dto;

import java.util.UUID;

public record SkuListItemResponse(
        UUID skuId,
        UUID productId,
        String productName,
        String brand,
        String categoryName,
        String size,
        String skuCode,
        String defaultSellingPrice,
        int sellableQuantity,
        boolean active,
        long version
) {
    public SkuListItemResponse(
            UUID skuId,
            UUID productId,
            String productName,
            String size,
            String skuCode,
            String defaultSellingPrice,
            int sellableQuantity,
            boolean active,
            long version) {
        this(skuId, productId, productName, null, null, size, skuCode, defaultSellingPrice, sellableQuantity, active, version);
    }
}
