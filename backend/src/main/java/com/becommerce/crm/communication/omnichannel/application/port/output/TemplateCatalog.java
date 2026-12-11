package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.List;

/** Modelos cadastrados na conta do WhatsApp. Faz chamada externa: só fora da requisição. */
public interface TemplateCatalog {

    /** {@code sendable} falso: usa recurso que ainda não enviamos. */
    record RemoteTemplate(String name, String language, String category, String status, String body,
                          boolean sendable) {
    }

    List<RemoteTemplate> list(String accountId, String secretsRef);
}
