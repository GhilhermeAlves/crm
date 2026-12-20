package com.becommerce.crm.masterdata.company.mail;

import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A conta de envio vem do canal de e-mail conectado em Canais (V212). */
class CompanyMailChannelSourceTest {

    private final CompanyMailSettingsJpaRepository repository = mock(CompanyMailSettingsJpaRepository.class);
    private final MailPasswordCipher cipher = new MailPasswordCipher("chave-teste", "");
    private final CompanyMailService service =
            new CompanyMailService(repository, cipher, "https://crm.test", "pg@x.com");
    private final UUID companyId = UUID.randomUUID();
    private final UUID channelId = UUID.randomUUID();

    @AfterEach
    void clean() {
        TenantContext.clear();
    }

    @Test
    void useChannel_semConta_criaComSenhaCifradaEOrigem() {
        when(repository.findById(companyId)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.useChannel(companyId, channelId, "clinica@gmail.com", "smtp.gmail.com", 465, "segredo");

        ArgumentCaptor<CompanyMailSettingsJpaEntity> saved = ArgumentCaptor.forClass(CompanyMailSettingsJpaEntity.class);
        verify(repository).save(saved.capture());
        CompanyMailSettingsJpaEntity s = saved.getValue();
        assertThat(s.getSourceChannelId()).isEqualTo(channelId);
        assertThat(s.getEmail()).isEqualTo("clinica@gmail.com");
        assertThat(s.getHost()).isEqualTo("smtp.gmail.com");
        assertThat(s.getPort()).isEqualTo(465);
        assertThat(s.getPasswordCipher()).doesNotContain("segredo");
        assertThat(cipher.decrypt(s.getPasswordCipher())).isEqualTo("segredo");
        assertThat(TenantContext.hasCompanyId()).isFalse();
    }

    @Test
    void useChannel_mantemRemetenteEModeloDoConvite() {
        CompanyMailSettingsJpaEntity existing = new CompanyMailSettingsJpaEntity(companyId);
        existing.update("antigo@clinica.com", "Clínica Bela", "smtp.clinica.com", 587, "x", null);
        existing.updateInviteTemplate(true, null, "#aa2233", "Oi!", null, null, null);
        when(repository.findById(companyId)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.useChannel(companyId, channelId, "clinica@gmail.com", "smtp.gmail.com", 465, "segredo");

        assertThat(existing.getSenderName()).isEqualTo("Clínica Bela");
        assertThat(existing.getInviteTitle()).isEqualTo("Oi!");
        assertThat(existing.getEmail()).isEqualTo("clinica@gmail.com");
        assertThat(existing.getSourceChannelId()).isEqualTo(channelId);
    }

    @Test
    void detachChannel_soDesligaQuandoForOCanalQueEnvia() {
        CompanyMailSettingsJpaEntity existing = new CompanyMailSettingsJpaEntity(companyId);
        existing.useChannel(channelId, "clinica@gmail.com", "smtp.gmail.com", 465, "x");
        when(repository.findById(companyId)).thenReturn(Optional.of(existing));

        service.detachChannel(companyId, UUID.randomUUID());
        verify(repository, never()).save(any());
        assertThat(existing.getSourceChannelId()).isEqualTo(channelId);

        service.detachChannel(companyId, channelId);
        verify(repository).save(existing);
        assertThat(existing.getSourceChannelId()).isNull();
    }

    @Test
    void sourceChannel_devolveOCanalDaConta() {
        CompanyMailSettingsJpaEntity existing = new CompanyMailSettingsJpaEntity(companyId);
        existing.useChannel(channelId, "clinica@gmail.com", "smtp.gmail.com", 465, "x");
        when(repository.findById(companyId)).thenReturn(Optional.of(existing));

        assertThat(service.sourceChannel(companyId)).contains(channelId);
    }
}
