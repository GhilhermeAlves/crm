package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.Map;
import java.util.UUID;

/**
 * Executa o passo HTTP_REQUEST de um fluxo (implementado pelo módulo de Integrações).
 * Devolve o corpo da resposta como mapa para virar {@code {{variavel.<saveAs>.*}}}.
 */
public interface FlowHttpStepRunner {

    /** Contexto para interpolar URL, parâmetros e corpo. */
    record Context(UUID conversationId, UUID contactId, String phone, String lastMessage,
                   Map<String, Object> variables) {
    }

    /** @throws RuntimeException com mensagem em português quando a chamada falha. */
    Map<String, Object> run(UUID companyId, UUID connectionId, Context context);

    /** Dados do contato para {@code {{contato.*}}} (nome, telefone, e-mail, id). */
    Map<String, Object> contact(UUID companyId, UUID contactId, String phone);
}
