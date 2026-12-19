package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Criação/atualização de canal. {@code secretsRef} é a referência legada (nome de
 * variável de ambiente). {@code credentials} é o token em texto puro: o serviço cifra
 * e nunca o devolve; vazio mantém o atual. {@code email} só vale para canais EMAIL.
 * {@code ignoreGroups} nulo mantém o valor atual (ligado em canal novo).
 */
public record ChannelRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull ChannelType type,
        @NotNull ChannelProvider provider,
        String externalId,
        String config,
        String secretsRef,
        ChannelStatus status,
        Boolean ignoreGroups,
        @Size(max = 4096) String credentials,
        UUID botFlowId,
        @Valid EmailSettings email
) {

    public ChannelRequest(String name, ChannelType type, ChannelProvider provider, String externalId,
                          String config, String secretsRef, ChannelStatus status, Boolean ignoreGroups) {
        this(name, type, provider, externalId, config, secretsRef, status, ignoreGroups, null, null, null);
    }

    /**
     * Conta de e-mail. No Gmail, servidores e portas são fixos; a senha é a "senha de app".
     * A primeira conta conectada já envia os e-mails do sistema.
     */
    public record EmailSettings(
            @NotBlank @Size(max = 254) String address,
            @Size(max = 254) String username,
            @Size(max = 512) String password,
            @Size(max = 255) String imapHost,
            Integer imapPort,
            @Size(max = 255) String smtpHost,
            Integer smtpPort,
            Boolean smtpSsl,
            /** true: esta conta passa a enviar convites e formulários. */
            Boolean useForSystemMail
    ) {
        @Override
        public String toString() {
            return "EmailSettings[address=" + address + ", password=***]";
        }
    }

    @Override
    public String toString() {
        return "ChannelRequest[name=" + name + ", type=" + type + ", provider=" + provider
                + ", externalId=" + externalId + ", credentials=" + (credentials == null ? "null" : "***") + "]";
    }
}
