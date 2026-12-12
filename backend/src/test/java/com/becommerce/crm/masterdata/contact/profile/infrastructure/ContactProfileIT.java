package com.becommerce.crm.masterdata.contact.profile.infrastructure;

import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.infrastructure.persistence.OmnichannelInboxQueryRepositoryImpl;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ficha de relacionamento no esquema real: autorização, carteira, etiquetas e isolamento. */
@Testcontainers
class ContactProfileIT {

    private UUID company;
    private UUID other;
    private UUID ana;
    private UUID contact;
    private UUID conversation;
    private ContactProfileRepositoryImpl repo;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        other = RealSchemaDatabase.company("Empresa B");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        contact = UUID.randomUUID();
        conversation = UUID.randomUUID();
        UUID channel = UUID.randomUUID();
        var admin = RealSchemaDatabase.admin();
        admin.update("INSERT INTO contacts (id, company_id, first_name, last_name, phone)"
                + " VALUES (?, ?, 'Maria', 'Souza', '(11) 99999-8888')", contact, company);
        admin.update("INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)"
                + " VALUES (?, ?, 'WHATSAPP', 'FAKE', 'WhatsApp', ?)", channel, company, channel.toString());
        admin.update("INSERT INTO omnichannel_conversations (id, company_id, channel_id, contact_id,"
                + " external_phone, status, handoff_mode, last_message_at)"
                + " VALUES (?, ?, ?, ?, '551199998888', 'OPEN', 'HUMAN', CURRENT_TIMESTAMP)",
                conversation, company, channel, contact);
        TenantContext.setCompanyId(company);
        repo = new ContactProfileRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void empresaECargo_gravamLimpamEVaziosViramNulo() {
        repo.save(company, contact, new ContactProfileRequest(MessagingConsent.UNKNOWN, null, null, null,
                "  Padaria Central ", "Gerente"));
        var profile = repo.find(company, contact).orElseThrow();
        assertEquals("Padaria Central", profile.companyName());
        assertEquals("Gerente", profile.jobTitle());

        repo.save(company, contact, new ContactProfileRequest(MessagingConsent.UNKNOWN, null, null, null, " ", null));
        profile = repo.find(company, contact).orElseThrow();
        assertEquals(null, profile.companyName());
        assertEquals(null, profile.jobTitle());
    }

    @Test
    void gravaAFicha_eGuardaOHistoricoDaAutorizacao() {
        assertTrue(repo.find(company, contact).isEmpty());
        repo.save(company, contact, new ContactProfileRequest(MessagingConsent.GRANTED, null, ana, null));
        repo.save(company, contact, new ContactProfileRequest(MessagingConsent.DENIED, null, ana, "551199998888"));
        repo.appendConsent(company, contact, MessagingConsent.DENIED, ana, "Ana");

        var profile = repo.find(company, contact).orElseThrow();
        assertEquals(MessagingConsent.DENIED, profile.consent());
        assertEquals(ana, profile.assigneeId());
        assertEquals("551199998888", profile.preferredPhone());
        assertEquals("Ana", repo.consentHistory(company, contact, 10).get(0).actorName());
        assertEquals(List.of("(11) 99999-8888", "551199998888"), repo.phones(company, contact));
        assertEquals(conversation, repo.stats(company, contact).conversationId());
        assertTrue(repo.isActiveMember(company, ana));
        assertFalse(repo.isActiveMember(other, ana));
        assertFalse(repo.queueExists(company, UUID.randomUUID()));

        TenantContext.setCompanyId(other);
        assertTrue(repo.find(company, contact).isEmpty());
        assertTrue(repo.consentHistory(company, contact, 10).isEmpty());
    }

    @Test
    void recusaValePeloCadastroEPeloNumero_comOuSemNonoDigito() {
        assertFalse(repo.denies(company, contact, "5511999998888"));
        repo.save(company, contact, new ContactProfileRequest(MessagingConsent.DENIED, null, null, null));

        assertTrue(repo.denies(company, contact, null));
        for (String phone : List.of("5511999998888", "551199998888", "+55 (11) 99999-8888", "11999998888")) {
            assertTrue(repo.denies(company, null, phone), phone);
        }
        assertFalse(repo.denies(company, null, "5521999998888"));
        assertFalse(repo.denies(company, null, "99998888"));
        assertFalse(repo.denies(company, UUID.randomUUID(), null));
    }

    @Test
    void etiquetas_reaproveitamONome_eFiltramAsConversas() {
        repo.replaceTags(company, contact, List.of("VIP", "Retorno"));
        repo.replaceTags(company, contact, List.of("vip"));
        var tags = repo.tags(company, contact);
        assertEquals(List.of("VIP"), tags.stream().map(tag -> tag.name()).toList());
        // Etiqueta que ninguém usa sai da lista.
        assertEquals(tags, repo.tagsInUse(company));

        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());
        LocalDateTime now = LocalDateTime.now();
        var byTag = new InboxFilter(null, null, null, null, null, false, null, null, false, null, null, null,
                tags.get(0).id());
        assertEquals(List.of(conversation), inbox.search(company, ana, byTag, now, 0, 20).content().stream()
                .map(c -> c.id()).toList());
        var unknown = new InboxFilter(null, null, null, null, null, false, null, null, false, null, null, null,
                UUID.randomUUID());
        assertTrue(inbox.search(company, ana, unknown, now, 0, 20).content().isEmpty());

        TenantContext.setCompanyId(other);
        assertTrue(repo.tagsInUse(company).isEmpty());
        assertTrue(repo.tags(company, contact).isEmpty());
    }
}
