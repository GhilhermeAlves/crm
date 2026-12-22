package com.becommerce.crm.masterdata.inventory.domain.event;

import java.util.UUID;

/** O saldo de um produto subiu (entrada ou ajuste): quem pediu para ser avisado pode ser chamado. */
public record StockReplenishedEvent(UUID companyId, UUID itemId, String itemName, int previousQuantity,
                                    int newQuantity) {
}
