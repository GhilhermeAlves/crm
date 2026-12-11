package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NoteRequest(
        @NotBlank(message = "Escreva a anotação.")
        @Size(max = 2000, message = "A anotação pode ter até 2000 caracteres.") String body) {
}
