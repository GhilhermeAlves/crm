package com.becommerce.crm.masterdata.catalog.application.port.output;

import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductDetailsRepository {

    Optional<ProductDetails> find(UUID companyId, UUID itemId);

    List<ProductDetails> findAll(UUID companyId);

    void save(UUID companyId, ProductDetails details);
}
