package com.becommerce.crm.automation.ai.application.email;

import java.util.List;

/** Tudo que a Eva sabe da pessoa ao escrever. {@code previousSubject} só no follow-up. */
public record EmailContext(String firstName, String fullName, String email, String companyName,
                           String opportunity, List<String> recentMessages, List<String> catalog,
                           String previousSubject) {

    public EmailContext {
        recentMessages = recentMessages == null ? List.of() : List.copyOf(recentMessages);
        catalog = catalog == null ? List.of() : List.copyOf(catalog);
    }

    public EmailContext withPreviousSubject(String subject) {
        return new EmailContext(firstName, fullName, email, companyName, opportunity, recentMessages, catalog, subject);
    }
}
