package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.Optional;
import java.util.UUID;

/**
 * Conta que envia os e-mails do sistema (convites, formulários e redefinição de
 * senha). Ela vem do canal de e-mail conectado em Canais: conectar o e-mail uma vez
 * serve para atender e para enviar.
 */
public interface SystemMailAccount {

    /** Canal de e-mail que envia hoje, se houver. */
    Optional<UUID> sourceChannel(UUID companyId);

    /** Se a empresa já tem conta de envio (de um canal ou cadastrada antes na página antiga). */
    boolean isConfigured(UUID companyId);

    /** Passa a enviar pela conta deste canal (SMTP já testado). */
    void useChannel(UUID companyId, UUID channelId, String address, String smtpHost, int smtpPort,
                    String password);

    /** O canal saiu: a conta de envio continua salva, mas sem canal. */
    void detachChannel(UUID companyId, UUID channelId);
}
