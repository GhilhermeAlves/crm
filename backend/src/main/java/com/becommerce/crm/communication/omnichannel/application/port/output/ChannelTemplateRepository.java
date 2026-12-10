package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.ApprovedTemplate;
import com.becommerce.crm.communication.omnichannel.application.dto.TemplateSyncStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Modelos aprovados dos canais e o modelo usado em cada mensagem. */
public interface ChannelTemplateRepository {

    /** Só os aprovados que sabemos enviar. */
    List<ApprovedTemplate> findApproved(UUID companyId, UUID channelId);

    /** Deixa o canal com estes modelos; os que sumiram da Meta deixam de ser oferecidos. */
    void replace(UUID companyId, UUID channelId, List<TemplateCatalog.RemoteTemplate> templates, LocalDateTime now);

    void requestSync(UUID companyId, UUID channelId, LocalDateTime now);

    void finishSync(UUID companyId, UUID channelId, String error, LocalDateTime now);

    TemplateSyncStatus syncStatus(UUID companyId, UUID channelId);

    void attach(UUID companyId, UUID messageId, WhatsAppProvider.TemplateMessage template);

    Optional<WhatsAppProvider.TemplateMessage> findByMessage(UUID companyId, UUID messageId);
}
