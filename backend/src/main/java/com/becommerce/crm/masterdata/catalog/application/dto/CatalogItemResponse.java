package com.becommerce.crm.masterdata.catalog.application.dto;

import com.becommerce.crm.masterdata.catalog.domain.CatalogItem;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CatalogItemResponse(
        UUID id,
        UUID companyId,
        CatalogItemType type,
        String name,
        String description,
        String category,
        BigDecimal price,
        String currency,
        String sku,
        String unit,
        Integer minStock,
        int quantity,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean madeToOrder
) {
    public CatalogItemResponse(UUID id, UUID companyId, CatalogItemType type, String name, String description,
                               String category, BigDecimal price, String currency, String sku, String unit,
                               Integer minStock, int quantity, boolean active, LocalDateTime createdAt,
                               LocalDateTime updatedAt) {
        this(id, companyId, type, name, description, category, price, currency, sku, unit, minStock, quantity,
                active, createdAt, updatedAt, false);
    }

    public static CatalogItemResponse from(CatalogItem i) {
        return new CatalogItemResponse(i.getId(), i.getCompanyId(), i.getType(), i.getName(),
                i.getDescription(), i.getCategory(), i.getPrice(), i.getCurrency(), i.getSku(),
                i.getUnit(), i.getMinStock(), i.getQuantity(),
                i.isActive(), i.getCreatedAt(), i.getUpdatedAt(), i.isMadeToOrder());
    }
}
