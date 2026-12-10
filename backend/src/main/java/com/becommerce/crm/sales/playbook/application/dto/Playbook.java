package com.becommerce.crm.sales.playbook.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Manual inteiro, na ordem em que aparece. {@code version} é a que a tela abriu. */
public record Playbook(
        int version,
        @NotNull(message = "Informe os itens do manual.")
        @Size(max = 300, message = "O manual aceita até 300 itens.")
        List<@NotNull(message = "Item do manual inválido.") @Valid PlaybookItem> items) {
}
