package com.becommerce.crm.masterdata.catalog.domain.exception;

/** O produto já foi usado (venda, estoque, procedimento): não dá para excluir, só desativar. */
public class CatalogItemInUseException extends RuntimeException {
    public CatalogItemInUseException(String name) {
        super("\"" + name + "\" já foi usado em vendas, estoque ou atendimentos. Desative em vez de excluir.");
    }
}
