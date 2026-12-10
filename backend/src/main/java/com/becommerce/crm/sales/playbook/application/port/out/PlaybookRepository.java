package com.becommerce.crm.sales.playbook.application.port.out;

import com.becommerce.crm.sales.playbook.application.dto.Playbook;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide.Step;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Manual de vendas do funil e os passos cumpridos em cada oportunidade. */
public interface PlaybookRepository {

    /** Manual nunca escrito: versão 0, sem itens. */
    Playbook find(UUID companyId, UUID pipelineId);

    /** Troca o manual inteiro; os itens com {@code id} são mantidos, com os passos já cumpridos. */
    void save(UUID companyId, UUID pipelineId, List<PlaybookItem> items);

    List<Step> steps(UUID companyId, UUID opportunityId, UUID stageId);

    void setDone(UUID companyId, UUID opportunityId, UUID itemId, boolean done, UUID userId);

    /** Passos obrigatórios destas etapas que faltam na oportunidade. */
    List<String> pendingSteps(UUID companyId, UUID opportunityId, Collection<UUID> stageIds);
}
