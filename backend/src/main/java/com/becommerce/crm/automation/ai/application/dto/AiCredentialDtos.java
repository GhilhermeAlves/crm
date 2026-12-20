package com.becommerce.crm.automation.ai.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Contratos da chave da OpenAI por empresa. A chave em si nunca sai do backend. */
public final class AiCredentialDtos {

    private AiCredentialDtos() { }

    /**
     * @param source COMPANY (chave própria), PLATFORM (chave do dono liberada) ou NONE
     * @param canManagePlatformAccess se quem consulta pode liberar a chave da plataforma
     */
    public record AiCredentialStatus(boolean hasOwnKey, String keyHint, Instant validatedAt,
                                     boolean platformKeyAllowed, String source,
                                     boolean canManagePlatformAccess) { }

    public record AiCredentialSaveRequest(@NotBlank @Size(min = 20, max = 300) String apiKey) { }

    public record AiPlatformAccessRequest(boolean allowed) { }

    /** Modelos para o combobox; {@code fromKey} indica que a lista foi conferida na chave. */
    public record AiModelOptions(java.util.List<String> models, boolean fromKey) { }
}
