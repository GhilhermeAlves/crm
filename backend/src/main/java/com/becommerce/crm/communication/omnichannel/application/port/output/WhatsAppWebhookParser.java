package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Normaliza payloads de webhook de provider para eventos normalizados,
 * desacoplando o serviço da estrutura específica do provider.
 */
public interface WhatsAppWebhookParser {

    /** Mensagem recebida normalizada. */
    /**
     * Mensagem normalizada. {@code from} é sempre o telefone do contato externo;
     * {@code fromMe} indica que ela saiu do próprio número do canal (enviada
     * pelo CRM ou digitada no celular do dono do número). Em grupo ({@code group}),
     * {@code from} é o id do grupo e {@code senderName} quem escreveu.
     */
    record InboundMessageData(String externalMessageId, String from, String to, String body,
                              String senderName, boolean fromMe, MessageType type, boolean group,
                              MediaRef media) {
        public InboundMessageData(String externalMessageId, String from, String to, String body,
                                  String senderName, boolean fromMe, MessageType type, boolean group) {
            this(externalMessageId, from, to, body, senderName, fromMe, type, group, null);
        }

        public InboundMessageData(String externalMessageId, String from, String to, String body,
                                  String senderName, boolean fromMe, MessageType type) {
            this(externalMessageId, from, to, body, senderName, fromMe, type, false);
        }

        public InboundMessageData(String externalMessageId, String from, String to, String body) {
            this(externalMessageId, from, to, body, null, false, MessageType.TEXT);
        }

        public InboundMessageData(String externalMessageId, String from, String to, String body,
                                  String senderName) {
            this(externalMessageId, from, to, body, senderName, false, MessageType.TEXT);
        }

        public InboundMessageData(String externalMessageId, String from, String to, String body,
                                  String senderName, boolean fromMe) {
            this(externalMessageId, from, to, body, senderName, fromMe, MessageType.TEXT);
        }
    }

    /**
     * Arquivo anunciado na mensagem, ainda no provedor. {@code id} nulo = é baixado pelo id da
     * mensagem. Nome e tamanho nem sempre vêm.
     */
    record MediaRef(String id, String mimeType, String fileName, Long sizeBytes) {
    }

    /** Atualização de status (SENT/DELIVERED/READ/FAILED) normalizada. */
    record StatusData(String externalMessageId, MessageStatus status, String error) {
    }

    /**
     * Quebra um payload em eventos individuais (uma mensagem ou um status cada).
     * A Meta agrupa vários no mesmo POST; a Evolution manda um por vez.
     */
    default List<Map<String, Object>> splitEvents(Map<String, Object> raw) {
        return List.of(raw);
    }

    boolean isInboundMessage(Map<String, Object> raw);

    Optional<InboundMessageData> parseInboundMessage(Map<String, Object> raw);

    /**
     * Por que {@link #parseInboundMessage} descartou a mensagem (sem dados do
     * contato): ex. {@code grupo}, {@code status}, {@code lid-sem-numero}.
     */
    default String inboundSkipReason(Map<String, Object> raw) {
        return "desconhecido";
    }

    /** Descartes esperados (grupo, status) não precisam de aviso no log. */
    default boolean isExpectedSkip(String reason) {
        return false;
    }

    boolean isStatusUpdate(Map<String, Object> raw);

    Optional<StatusData> parseStatusUpdate(Map<String, Object> raw);

    /** Referência de canal (instância do provider = externalId do canal), p/ resolver a empresa. */
    String providerChannelReference(Map<String, Object> raw);

    /** Nome do provider (para logs, sem expor secrets). */
    String providerName();
}