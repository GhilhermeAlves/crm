package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.UUID;

/**
 * Abstração de provider de mensageria, desacoplada da API externa.
 * O domínio de CRM não conhece classes do provider; o adapter concreto
 * (Evolution API, fake) implementa esta porta.
 */
public interface WhatsAppProvider {

    /** Resultado de envio: identificador externo da mensagem (key.id). */
    record SendResult(String externalMessageId) {
    }

    record SendRequest(UUID companyId, UUID channelId, String phoneNumberId,
                       String to, String body, String secretsRef) {
    }

    /**
     * Envia uma mensagem de texto. Retorna o identificador externo do provedor.
     * Lança {@link com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException} em falha.
     */
    SendResult send(SendRequest request);

    /**
     * Mostra "digitando…" para {@code request.to()} por até {@code millis}. Só aparência: providers sem
     * suporte ignoram, e falhas nunca são propagadas.
     */
    default void sendTyping(SendRequest request, int millis) {
    }

    /** Nome do provider (para logs/observabilidade, sem expor secrets). */
    String providerName();

    /** Arquivo de uma mensagem recebida (áudio, imagem, documento). */
    record MediaContent(byte[] data, String mimeType, String fileName) {
    }

    /**
     * Baixa a mídia de uma mensagem recebida. {@code instance} é o externalId do canal;
     * {@code externalMessageId}, o id da mensagem ou, na Meta, o do arquivo. Vazio quando o provider não suporta ou a mídia não está disponível.
     */
    default java.util.Optional<MediaContent> downloadMedia(String instance, String externalMessageId,
                                                           String secretsRef) {
        return java.util.Optional.empty();
    }

    /**
     * Endereço da foto de perfil de quem escreveu. {@code instance} é o externalId do canal. Vazio quando o
     * provider não suporta ou a pessoa esconde a foto.
     */
    default java.util.Optional<String> profilePictureUrl(String instance, String number, String secretsRef) {
        return java.util.Optional.empty();
    }

    /** Nome do perfil (pushName) guardado pelo provider para o número. Vazio quando não há. */
    default java.util.Optional<String> profileName(String instance, String number, String secretsRef) {
        return java.util.Optional.empty();
    }

    /**
     * Envia uma mensagem de voz (nota de voz do WhatsApp). Providers sem suporte
     * lançam {@link com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException}
     * — o chamador cai para texto.
     */
    default SendResult sendVoice(SendRequest request, byte[] audio) {
        throw new com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException(
                providerName() + " não envia voz");
    }

    /** Arquivo a enviar; {@code caption} nulo = sem legenda. */
    record OutboundMedia(byte[] data, String mimeType, String fileName, String caption) {

        /** {@code image}, {@code audio}, {@code video} ou {@code document}, como os provedores chamam. */
        public String kind() {
            String kind = mimeType.substring(0, mimeType.indexOf('/'));
            return "image".equals(kind) || "audio".equals(kind) || "video".equals(kind) ? kind : "document";
        }
    }

    /** Envia um arquivo. */
    default SendResult sendMedia(SendRequest request, OutboundMedia media) {
        throw new com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException(
                "Este canal não envia arquivos");
    }

    /** Campo do modelo; {@code name} nulo = campo numerado, que vale pela posição. */
    record TemplateParameter(String name, String value) {
    }

    /** Modelo aprovado, com os campos preenchidos. */
    record TemplateMessage(String name, String language, java.util.List<TemplateParameter> parameters) {
    }

    /** Envia um modelo aprovado: é o único envio aceito fora da janela de 24h. */
    default SendResult sendTemplate(SendRequest request, TemplateMessage template) {
        throw new com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException(
                "Este canal não usa modelos aprovados");
    }
}
