package com.becommerce.crm.automation.ai.domain;

/**
 * A empresa não tem chave da OpenAI cadastrada e não está liberada para usar a
 * chave da plataforma. Não é recuperável: nenhum fallback resolve.
 */
public class AiKeyMissingException extends AiProviderException {

    private static final long serialVersionUID = 1L;

    public AiKeyMissingException() {
        super("Cadastre a chave da OpenAI da empresa em Configurações > Agente de IA.", false);
    }
}
