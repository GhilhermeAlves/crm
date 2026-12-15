package com.becommerce.crm.automation.publication.infrastructure.publisher;

import com.becommerce.crm.automation.publication.application.port.output.SocialPublisherPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

@Component
public class SimulatedMetaPublisherAdapter implements SocialPublisherPort {
    private static final Logger log = LoggerFactory.getLogger(SimulatedMetaPublisherAdapter.class);

    @Override
    public boolean supports(String channelType, String provider) {
        if (channelType == null) return false;
        String t = channelType.toUpperCase(Locale.ROOT);
        String p = provider == null ? "" : provider.toUpperCase(Locale.ROOT);
        boolean metaProvider = p.isBlank() || p.startsWith("META") || p.equals("FACEBOOK");
        return metaProvider && ("INSTAGRAM".equals(t) || "FACEBOOK".equals(t));
    }

    @Override
    public PublishResult publish(PublishCommand command) {
        String externalId = "sim-" + command.target().getChannelType().toLowerCase(Locale.ROOT) + "-" + UUID.randomUUID();
        log.info("[SIMULATED META PUBLISH] publication={} targetChannel={} type={} media={} externalId={}",
                command.publication().getId(), command.target().getChannelId(), command.publication().getType(),
                command.media().size(), externalId);
        return new PublishResult(true, externalId,
                "Publicação registrada no modo sandbox (adapter Meta plugável; sem chamada externa).");
    }
}
