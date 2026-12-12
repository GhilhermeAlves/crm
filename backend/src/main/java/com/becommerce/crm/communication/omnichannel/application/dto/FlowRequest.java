package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record FlowRequest(
        @NotBlank(message = "Dê um nome ao fluxo.") @Size(max = 120, message = "O nome pode ter até 120 caracteres.")
        String name,
        boolean stopOnReply,
        @NotEmpty(message = "Adicione pelo menos um passo.") @Size(max = 20, message = "O fluxo pode ter até 20 passos.")
        List<FlowStep> steps) {
}
