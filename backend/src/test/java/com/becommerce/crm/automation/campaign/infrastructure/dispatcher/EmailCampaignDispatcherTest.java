package com.becommerce.crm.automation.campaign.infrastructure.dispatcher;

import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.ai.application.email.EmailDraftException;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignChannelDispatcher;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailCampaignDispatcherTest {

    private final AiEmailService aiEmail = mock(AiEmailService.class);
    private final EmailCampaignDispatcher dispatcher = new EmailCampaignDispatcher(aiEmail);
    private final UUID companyId = UUID.randomUUID();
    private final UUID agentId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();
    private final CampaignChannelDispatcher.SendCommand cmd =
            new CampaignChannelDispatcher.SendCommand(companyId, null, null, null, contactId);

    @Test
    void supportsOnlyEmail() {
        assertThat(dispatcher.supports("EMAIL")).isTrue();
        assertThat(dispatcher.supports("WHATSAPP")).isFalse();
    }

    @Test
    void writesAndSendsForTheRecipient() {
        when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.empty());
        when(aiEmail.draft(companyId, agentId, "Kit", contactId, null, null)).thenReturn(new EmailDraft("A", "B"));

        var result = dispatcher.send(cmd, agentId, "Kit");

        verify(aiEmail).send(companyId, contactId, new EmailDraft("A", "B"));
        assertThat(result.subject()).isEqualTo("A");
    }

    @Test
    void blockedRecipientBecomesDispatchException() {
        when(aiEmail.blockedReason(companyId, contactId))
                .thenReturn(Optional.of("O contato pediu para não receber e-mails."));

        assertThatThrownBy(() -> dispatcher.send(cmd, agentId, "Kit"))
                .isInstanceOf(CampaignChannelDispatcher.DispatchException.class)
                .hasMessageContaining("não receber");
        verify(aiEmail, never()).send(companyId, contactId, new EmailDraft("A", "B"));
    }

    @Test
    void writerFailureBecomesDispatchException() {
        when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.empty());
        when(aiEmail.draft(companyId, agentId, "Kit", contactId, null, null))
                .thenThrow(new EmailDraftException("A IA não conseguiu escrever."));

        assertThatThrownBy(() -> dispatcher.send(cmd, agentId, "Kit"))
                .isInstanceOf(CampaignChannelDispatcher.DispatchException.class)
                .hasMessageContaining("não conseguiu");
    }

    @Test
    void sendWithoutRecipientIsRejected() {
        var noRecipient = new CampaignChannelDispatcher.SendCommand(companyId, null, null, null, null);
        assertThatThrownBy(() -> dispatcher.send(noRecipient, agentId, "Kit"))
                .isInstanceOf(CampaignChannelDispatcher.DispatchException.class);
    }

    @Test
    void deletedAgentBecomesDispatchExceptionWithoutCallingTheAi() {
        assertThatThrownBy(() -> dispatcher.send(cmd, null, "Kit"))
                .isInstanceOf(CampaignChannelDispatcher.DispatchException.class)
                .hasMessage("O agente de e-mail desta campanha foi excluído.");
        org.mockito.Mockito.verifyNoInteractions(aiEmail);
    }
}
