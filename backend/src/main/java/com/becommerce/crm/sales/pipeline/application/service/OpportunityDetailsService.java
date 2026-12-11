package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.sales.pipeline.application.dto.AddItemRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityItem;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateItemRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository.CatalogPrice;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository.Entry;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.exception.OpportunityNotFoundException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/** Ficha da oportunidade e os produtos dela. Com produtos, o valor é a soma deles. */
@Service
public class OpportunityDetailsService {

    /** Limite da coluna {@code opportunities.value}, com folga para a soma. */
    private static final BigDecimal MAX_VALUE = new BigDecimal("9999999999.99");
    private static final int MAX_ITEMS = 100;

    private final OpportunityUseCase opportunities;
    private final OpportunityDetailsRepository details;
    private final OpportunityRepository repository;
    private final PipelineBoardRepository board;
    private final OpportunityEventRepository events;

    public OpportunityDetailsService(OpportunityUseCase opportunities, OpportunityDetailsRepository details,
                                     OpportunityRepository repository, PipelineBoardRepository board,
                                     OpportunityEventRepository events) {
        this.opportunities = opportunities;
        this.details = details;
        this.repository = repository;
        this.board = board;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public OpportunityDetails details(UUID companyId, UUID opportunityId, boolean canSeeConversations) {
        OpportunityResponse opportunity = opportunities.getById(companyId, opportunityId);
        return inTenant(companyId, () -> new OpportunityDetails(opportunity,
                details.summary(companyId, opportunityId), details.stages(companyId, opportunityId),
                details.items(companyId, opportunityId),
                canSeeConversations ? details.lastConversation(companyId, opportunity.contactId()).orElse(null)
                        : null));
    }

    @Transactional
    public void addItem(UUID companyId, UUID opportunityId, AddItemRequest request, UUID userId) {
        change(companyId, opportunityId, userId, opportunity -> {
            if (details.items(companyId, opportunityId).size() >= MAX_ITEMS) {
                throw new PipelineValidationException("A oportunidade aceita até " + MAX_ITEMS + " produtos.");
            }
            CatalogPrice catalog = details.catalogItem(companyId, request.catalogItemId()).orElseThrow(
                    () -> new PipelineValidationException("Este produto não está mais disponível no catálogo."));
            BigDecimal price = request.unitPrice() != null ? request.unitPrice() : catalog.price();
            if (price == null) {
                throw new PipelineValidationException("Este produto não tem preço no catálogo. Informe o preço.");
            }
            var item = new OpportunityItem(UUID.randomUUID(), request.catalogItemId(), catalog.name(),
                    request.quantity(), price);
            details.addItem(companyId, opportunityId, item);
            return Entry.change(OpportunityEventType.ITEM, null, describe(item));
        });
    }

    @Transactional
    public void updateItem(UUID companyId, UUID opportunityId, UUID itemId, UpdateItemRequest request, UUID userId) {
        change(companyId, opportunityId, userId, opportunity -> {
            OpportunityItem before = requireItem(companyId, opportunityId, itemId);
            if (before.quantity().compareTo(request.quantity()) == 0
                    && before.unitPrice().compareTo(request.unitPrice()) == 0) {
                return null;
            }
            details.updateItem(companyId, itemId, request.quantity(), request.unitPrice());
            return Entry.change(OpportunityEventType.ITEM, describe(before), describe(new OpportunityItem(itemId,
                    before.catalogItemId(), before.name(), request.quantity(), request.unitPrice())));
        });
    }

    @Transactional
    public void removeItem(UUID companyId, UUID opportunityId, UUID itemId, UUID userId) {
        change(companyId, opportunityId, userId, opportunity -> {
            OpportunityItem item = requireItem(companyId, opportunityId, itemId);
            details.removeItem(companyId, itemId);
            return Entry.change(OpportunityEventType.ITEM, describe(item), null);
        });
    }

    /** Trava, altera, registra e acerta o valor. Sem produtos (ou com soma zero), o valor fica como está. */
    private void change(UUID companyId, UUID opportunityId, UUID userId, Function<Opportunity, Entry> action) {
        inTenant(companyId, () -> {
            board.lockByOpportunity(companyId, opportunityId);
            Opportunity opportunity = repository.findById(opportunityId)
                    .filter(o -> o.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new OpportunityNotFoundException(opportunityId));
            if (opportunity.getStatus() != OpportunityStatus.OPEN) {
                throw new PipelineValidationException("Reabra a oportunidade para mudar os produtos.");
            }
            Entry entry = action.apply(opportunity);
            if (entry == null) {
                return null;
            }
            events.add(companyId, opportunityId, userId, entry);
            BigDecimal before = opportunity.getValue();
            BigDecimal total = details.items(companyId, opportunityId).stream().map(OpportunityItem::total)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(MAX_VALUE) > 0) {
                throw new PipelineValidationException("A soma dos produtos passou do limite.");
            }
            if (total.signum() > 0 && total.compareTo(before) != 0) {
                opportunity.update(null, total, null, null, null);
                repository.save(opportunity);
                events.add(companyId, opportunityId, userId, Entry.change(OpportunityEventType.VALUE,
                        before.toPlainString(), opportunity.getValue().toPlainString()));
            }
            return null;
        });
    }

    private OpportunityItem requireItem(UUID companyId, UUID opportunityId, UUID itemId) {
        return details.items(companyId, opportunityId).stream().filter(i -> i.id().equals(itemId)).findFirst()
                .orElseThrow(() -> new PipelineConflictException("Este produto já foi removido da oportunidade."));
    }

    private static String describe(OpportunityItem item) {
        return item.quantity().stripTrailingZeros().toPlainString().replace('.', ',') + " × " + item.name()
                + " a R$ " + item.unitPrice().setScale(2).toPlainString().replace('.', ',');
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
