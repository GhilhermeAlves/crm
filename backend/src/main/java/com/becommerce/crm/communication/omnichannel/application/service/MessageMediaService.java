package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.masterdata.company.application.service.CompanyQuotaService;
import com.becommerce.crm.masterdata.quota.domain.exception.QuotaExceededException;
import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.MediaRules;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/** Baixa, guarda e abre os arquivos das conversas. */
@Service
public class MessageMediaService {

    private static final Logger log = LoggerFactory.getLogger(MessageMediaService.class);
    private static final int DOWNLOAD_ATTEMPTS = 2;

    private final MessageMediaRepository repository;
    private final WhatsAppProvider provider;
    private final CompanyQuotaService quota;
    private final InboxRealtimePublisher realtime;

    public MessageMediaService(MessageMediaRepository repository, WhatsAppProvider provider,
                               CompanyQuotaService quota, InboxRealtimePublisher realtime) {
        this.repository = repository;
        this.provider = provider;
        this.quota = quota;
        this.realtime = realtime;
    }

    /** Guarda o arquivo da mensagem recebida, se ela tiver um. Nunca falha: roda antes do assistente. */
    public void keepReceived(Channel channel, Message message) {
        try {
            boolean hasFile = message.getType() != MessageType.TEXT
                    || repository.find(message.getCompanyId(), message.getId()).isPresent();
            if (hasFile) {
                fetch(channel, message);
            }
        } catch (RuntimeException e) {
            log.warn("[WHATSAPP][MEDIA] arquivo não guardado (message={}): {}", message.getId(), e.getMessage());
        }
    }

    /**
     * Arquivo da mensagem recebida: o já guardado ou, na falta dele, o do provedor (que passa a
     * ficar guardado). Faz chamada externa: só pode ser usado fora da requisição.
     */
    public Optional<MediaFile> fetch(Channel channel, Message message) {
        UUID companyId = message.getCompanyId();
        Optional<MediaFile> stored = repository.load(companyId, message.getConversationId(), message.getId());
        if (stored.isPresent()) {
            return stored;
        }
        Long announced = repository.find(companyId, message.getId()).map(MessageMedia::sizeBytes).orElse(null);
        if (announced != null && announced > MediaRules.RECEIVED_MAX_BYTES) {
            finish(message, MediaStatus.TOO_LARGE);
            return Optional.empty();
        }
        String reference = repository.findProviderMediaId(companyId, message.getId())
                .orElse(message.getExternalMessageId());
        Optional<WhatsAppProvider.MediaContent> content;
        try {
            content = download(channel, reference).filter(c -> c.data() != null && c.data().length > 0);
        } catch (OmnichannelProviderException e) {
            finish(message, MediaStatus.UNAVAILABLE);
            throw e;
        }
        if (content.isEmpty()) {
            finish(message, MediaStatus.UNAVAILABLE);
            return Optional.empty();
        }
        MediaFile file = new MediaFile(content.get().data(), content.get().mimeType(), content.get().fileName(), null);
        finish(message, keep(message, file));
        return Optional.of(file);
    }

    /** Arquivo pedido na tela. Só abre para quem é da empresa da conversa. */
    public MediaFile open(UUID companyId, UUID conversationId, UUID messageId) {
        try {
            TenantContext.setCompanyId(companyId);
            return repository.load(companyId, conversationId, messageId)
                    .orElseThrow(() -> new OmnichannelNotFoundException(messageId, "Arquivo"));
        } finally {
            TenantContext.clear();
        }
    }

    private MediaStatus keep(Message message, MediaFile file) {
        if (file.data().length > MediaRules.RECEIVED_MAX_BYTES) {
            return MediaStatus.TOO_LARGE;
        }
        try {
            quota.assertCanAddSpace(message.getCompanyId(), file.data().length);
        } catch (QuotaExceededException e) {
            return MediaStatus.NO_SPACE;
        }
        repository.store(message.getCompanyId(), message.getId(), file, null);
        return MediaStatus.STORED;
    }

    private Optional<WhatsAppProvider.MediaContent> download(Channel channel, String reference) {
        for (int attempt = 1; ; attempt++) {
            try {
                return provider.downloadMedia(channel.getExternalId(), reference, channel.getCredentialRef());
            } catch (OmnichannelProviderException e) {
                if (attempt == DOWNLOAD_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    private void finish(Message message, MediaStatus status) {
        if (status != MediaStatus.STORED) {
            repository.markStatus(message.getCompanyId(), message.getId(), status);
        }
        realtime.publish(message.getCompanyId(), message.getConversationId(),
                InboxRealtimePublisher.Change.MESSAGE_STATUS);
    }
}
