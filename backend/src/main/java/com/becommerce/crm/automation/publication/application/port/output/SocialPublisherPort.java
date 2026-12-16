package com.becommerce.crm.automation.publication.application.port.output;

import com.becommerce.crm.automation.publication.domain.Publication;
import com.becommerce.crm.automation.publication.domain.PublicationMedia;
import com.becommerce.crm.automation.publication.domain.PublicationTarget;

import java.util.List;

public interface SocialPublisherPort {
    boolean supports(String channelType, String provider);
    PublishResult publish(PublishCommand command);

    record PublishCommand(Publication publication, PublicationTarget target, List<PublicationMedia> media) {}
    record PublishResult(boolean success, String externalPostId, String message) {}
}
