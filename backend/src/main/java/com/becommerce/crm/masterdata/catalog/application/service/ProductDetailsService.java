package com.becommerce.crm.masterdata.catalog.application.service;

import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;
import com.becommerce.crm.masterdata.catalog.application.port.output.CatalogItemRepository;
import com.becommerce.crm.masterdata.catalog.application.port.output.ProductDetailsRepository;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItem;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.catalog.domain.exception.CatalogItemInUseException;
import com.becommerce.crm.masterdata.catalog.domain.exception.CatalogItemNotFoundException;
import com.becommerce.crm.masterdata.catalog.domain.exception.InvalidCatalogItemException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Foto, código de barras, estoque, vitrine e variações da tela Produtos (V197). */
@Service
public class ProductDetailsService {

    private final CatalogItemRepository items;
    private final ProductDetailsRepository details;
    private final NamedParameterJdbcTemplate jdbc;

    public ProductDetailsService(CatalogItemRepository items, ProductDetailsRepository details,
                                 NamedParameterJdbcTemplate jdbc) {
        this.items = items;
        this.details = details;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<ProductDetails> list(UUID companyId) {
        try {
            TenantContext.setCompanyId(companyId);
            return details.findAll(companyId);
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional(readOnly = true)
    public ProductDetails get(UUID companyId, UUID itemId) {
        try {
            TenantContext.setCompanyId(companyId);
            requireProduct(companyId, itemId);
            return details.find(companyId, itemId).orElse(ProductDetails.empty(itemId));
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    public ProductDetails save(UUID companyId, UUID itemId, ProductDetails request) {
        try {
            TenantContext.setCompanyId(companyId);
            requireProduct(companyId, itemId);
            ProductDetails clean = clean(itemId, request);
            details.save(companyId, clean);
            return details.find(companyId, itemId).orElse(clean);
        } finally {
            TenantContext.clear();
        }
    }

    /** Exclui de vez; se o produto já foi usado em algum lugar, recusa e pede para desativar. */
    @Transactional
    public void delete(UUID companyId, UUID itemId) {
        try {
            TenantContext.setCompanyId(companyId);
            CatalogItem item = requireProduct(companyId, itemId);
            try {
                jdbc.update("DELETE FROM catalog_items WHERE company_id = :companyId AND id = :id",
                        new MapSqlParameterSource("companyId", companyId).addValue("id", itemId));
            } catch (DataIntegrityViolationException e) {
                throw new CatalogItemInUseException(item.getName());
            }
        } finally {
            TenantContext.clear();
        }
    }

    /** Textos sem espaços nas pontas, nomes de variação sem repetir. */
    static ProductDetails clean(UUID itemId, ProductDetails r) {
        Set<String> names = new HashSet<>();
        List<ProductDetails.Variant> variants = r.variants().stream().map(v -> {
            String name = v.name().strip();
            if (!names.add(name.toLowerCase())) {
                throw new InvalidCatalogItemException("Variação repetida: " + name);
            }
            return new ProductDetails.Variant(v.id(), name, blank(v.sku()), v.price(), v.stock(), v.active());
        }).toList();
        List<ProductDetails.Option> options = r.options().stream()
                .map(o -> new ProductDetails.Option(o.name().strip(),
                        o.values().stream().map(String::strip).distinct().toList()))
                .toList();
        return new ProductDetails(itemId, r.photoId(), blank(r.barcode()), r.trackStock(), r.showInStore(),
                options, variants);
    }

    private CatalogItem requireProduct(UUID companyId, UUID itemId) {
        CatalogItem item = items.findById(itemId).orElseThrow(() -> new CatalogItemNotFoundException(itemId));
        if (!item.getCompanyId().equals(companyId) || item.getType() != CatalogItemType.PRODUCT) {
            throw new CatalogItemNotFoundException(itemId);
        }
        return item;
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
