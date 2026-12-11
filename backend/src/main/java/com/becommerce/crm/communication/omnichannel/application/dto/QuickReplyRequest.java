package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QuickReplyRequest(
        @NotBlank(message = "Informe o atalho.") String shortcut,
        @NotBlank(message = "Escreva a mensagem do atalho.")
        @Size(max = 2000, message = "A mensagem pode ter até 2000 caracteres.") String body) {
}
