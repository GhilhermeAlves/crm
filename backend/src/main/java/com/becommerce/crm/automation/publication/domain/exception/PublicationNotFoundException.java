package com.becommerce.crm.automation.publication.domain.exception;

import java.util.UUID;

public class PublicationNotFoundException extends RuntimeException {
    public PublicationNotFoundException(UUID id) {
        super("Publicação não encontrada: " + id);
    }
}
