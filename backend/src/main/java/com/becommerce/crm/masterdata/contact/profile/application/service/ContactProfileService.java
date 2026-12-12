package com.becommerce.crm.masterdata.contact.profile.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactNotFoundException;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactValidationException;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileResponse;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactTagResponse;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository.Profile;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

/** Ficha de relacionamento do cliente: autorização de mensagens, carteira, número preferido e etiquetas. */
@Service
public class ContactProfileService {

    private static final int CONSENT_HISTORY = 20;

    private final ContactProfileRepository profiles;
    private final ContactRepository contacts;
    private final TenantAuditRecorder auditor;

    public ContactProfileService(ContactProfileRepository profiles, ContactRepository contacts,
                                 TenantAuditRecorder auditor) {
        this.profiles = profiles;
        this.contacts = contacts;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public ContactProfileResponse get(UUID companyId, UUID contactId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, contactId);
            return build(companyId, contactId);
        });
    }

    @Transactional
    public ContactProfileResponse update(UUID companyId, UUID contactId, ContactProfileRequest request,
                                         UUID actorId, String actorName) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, contactId);
            Profile before = profiles.find(companyId, contactId).orElse(Profile.EMPTY);
            validate(companyId, contactId, request, before);
            profiles.save(companyId, contactId, request);
            if (before.consent() != request.consent()) {
                profiles.appendConsent(companyId, contactId, request.consent(), actorId, actorName);
            }
            audit(companyId, contactId, "Ficha de relacionamento atualizada");
            return build(companyId, contactId);
        });
    }

    @Transactional
    public List<ContactTagResponse> setTags(UUID companyId, UUID contactId, List<String> names) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, contactId);
            // "VIP" e "vip" são a mesma etiqueta; vale a primeira escrita.
            Map<String, String> unique = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            names.forEach(name -> unique.putIfAbsent(name.trim(), name.trim()));
            profiles.replaceTags(companyId, contactId, List.copyOf(unique.values()));
            audit(companyId, contactId, "Etiquetas do cliente atualizadas");
            return profiles.tags(companyId, contactId);
        });
    }

    @Transactional(readOnly = true)
    public List<ContactTagResponse> tagsInUse(UUID companyId) {
        return inTenant(companyId, () -> profiles.tagsInUse(companyId));
    }

    /** Só confere o que mudou: um responsável que saiu da empresa não impede salvar o resto. */
    private void validate(UUID companyId, UUID contactId, ContactProfileRequest request, Profile before) {
        UUID queueId = request.defaultQueueId();
        if (queueId != null && !queueId.equals(before.queueId()) && !profiles.queueExists(companyId, queueId)) {
            throw new ContactValidationException("Setor não encontrado.");
        }
        UUID assigneeId = request.defaultAssigneeId();
        if (assigneeId != null && !assigneeId.equals(before.assigneeId())
                && !profiles.isActiveMember(companyId, assigneeId)) {
            throw new ContactValidationException("Responsável não encontrado na equipe.");
        }
        String phone = request.preferredPhone();
        if (phone != null && !phone.equals(before.preferredPhone())
                && !profiles.phones(companyId, contactId).contains(phone)) {
            throw new ContactValidationException("Escolha um dos números do cliente.");
        }
    }

    private ContactProfileResponse build(UUID companyId, UUID contactId) {
        Profile profile = profiles.find(companyId, contactId).orElse(Profile.EMPTY);
        ContactProfileRepository.Stats stats = profiles.stats(companyId, contactId);
        return new ContactProfileResponse(profile.consent(), profile.queueId(), profile.queueName(),
                profile.assigneeId(), profile.assigneeName(), profile.preferredPhone(),
                profiles.phones(companyId, contactId), profiles.tags(companyId, contactId),
                profiles.consentHistory(companyId, contactId, CONSENT_HISTORY), stats.conversationId(),
                stats.tickets(), stats.closedTickets(), stats.wonValue(), profile.companyName(),
                profile.jobTitle());
    }

    private void requireOwned(UUID companyId, UUID contactId) {
        contacts.findById(contactId)
                .filter(c -> c.getCompanyId().equals(companyId) && c.isActive())
                .orElseThrow(() -> new ContactNotFoundException(contactId));
    }

    private void audit(UUID companyId, UUID contactId, String description) {
        auditor.record(companyId, AuditAction.UPDATE, AuditModule.CONTACTS, "Contact",
                contactId.toString(), description, null, null);
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
