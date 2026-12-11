package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Arquivos das mensagens. */
public interface MessageMediaRepository {

    record MediaFile(byte[] data, String mimeType, String fileName, String caption) {
    }

    /** Anota que a mensagem recebida tem arquivo, ainda por baixar. */
    void register(UUID companyId, UUID messageId, WhatsAppWebhookParser.MediaRef ref);

    Optional<String> findProviderMediaId(UUID companyId, UUID messageId);

    /** Guarda o arquivo; {@code caption} e {@code userId} só existem nos enviados pela equipe. */
    void store(UUID companyId, UUID messageId, MediaFile file, UUID userId);

    void markStatus(UUID companyId, UUID messageId, MediaStatus status);

    Optional<MessageMedia> find(UUID companyId, UUID messageId);

    Map<UUID, MessageMedia> findByMessages(UUID companyId, Collection<UUID> messageIds);

    /** Só encontra se a mensagem for da conversa informada. */
    Optional<MediaFile> load(UUID companyId, UUID conversationId, UUID messageId);

    /** A equipe mandou algum arquivo nesta conversa depois de {@code after}? */
    boolean existsOutboundAfter(UUID companyId, UUID conversationId, LocalDateTime after);
}
