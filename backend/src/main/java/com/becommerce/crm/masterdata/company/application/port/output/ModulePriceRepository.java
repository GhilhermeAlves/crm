package com.becommerce.crm.masterdata.company.application.port.output;

import java.util.Map;
import java.util.UUID;

/**
 * Valores da vitrine do convite, lidos do Catálogo da empresa que convida: produtos (ou serviços)
 * ativos com código {@code MODULO-<MÓDULO>} ou {@code PLANO-<PLANO>}. Os mesmos itens ficam
 * visíveis para os agentes de IA pela ferramenta de catálogo.
 */
public interface ModulePriceRepository {

    /** Código (maiúsculo) → centavos; preço vazio no catálogo = nulo (sob consulta). */
    Map<String, Integer> findCatalogPrices(UUID companyId);
}
