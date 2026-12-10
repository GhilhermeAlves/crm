package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails.Summary;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails.TrailStage;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Ficha e produtos da oportunidade. */
public interface OpportunityDetailsRepository {

    record CatalogPrice(String name, BigDecimal price) {
    }

    Summary summary(UUID companyId, UUID opportunityId);

    List<TrailStage> stages(UUID companyId, UUID opportunityId);

    Optional<UUID> lastConversation(UUID companyId, UUID contactId);

    List<OpportunityItem> items(UUID companyId, UUID opportunityId);

    /** Item ativo do catálogo. */
    Optional<CatalogPrice> catalogItem(UUID companyId, UUID catalogItemId);

    void addItem(UUID companyId, UUID opportunityId, OpportunityItem item);

    void updateItem(UUID companyId, UUID itemId, BigDecimal quantity, BigDecimal unitPrice);

    void removeItem(UUID companyId, UUID itemId);
}
