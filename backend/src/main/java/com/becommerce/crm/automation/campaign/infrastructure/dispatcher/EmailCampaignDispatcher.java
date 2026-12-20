package com.becommerce.crm.automation.campaign.infrastructure.dispatcher;

import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailBlockedException;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.ai.application.email.EmailDraftException;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignChannelDispatcher;
import com.becommerce.crm.masterdata.company.mail.MailNotConfiguredException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Campanha por e-mail: a IA escreve para o destinatário e o e-mail sai pela conta da empresa. */
@Component
public class EmailCampaignDispatcher implements CampaignChannelDispatcher {

    public static final String AGENT_DELETED = "O agente de e-mail desta campanha foi excluído.";

    public record EmailResult(String subject) {
    }

    private final AiEmailService aiEmail;

    public EmailCampaignDispatcher(AiEmailService aiEmail) {
        this.aiEmail = aiEmail;
    }

    @Override
    public boolean supports(String channelType) {
        return "EMAIL".equalsIgnoreCase(channelType);
    }

    /** Sem agente/objetivo não dá para escrever: a execução chama a sobrecarga abaixo. */
    @Override
    public SendResult send(SendCommand command) {
        throw new DispatchException("Campanha de e-mail sem agente e objetivo.");
    }

    public EmailResult send(SendCommand command, UUID agentProfileId, String objective) {
        if (command.recipientId() == null) {
            throw new DispatchException("Destinatário inválido.");
        }
        if (agentProfileId == null) {
            throw new DispatchException(AGENT_DELETED);
        }
        aiEmail.blockedReason(command.companyId(), command.recipientId()).ifPresent(reason -> {
            throw new DispatchException(reason);
        });
        try {
            EmailDraft draft = aiEmail.draft(command.companyId(), agentProfileId, objective,
                    command.recipientId(), null, null);
            aiEmail.send(command.companyId(), command.recipientId(), draft);
            return new EmailResult(draft.subject());
        } catch (EmailDraftException | EmailBlockedException | MailNotConfiguredException e) {
            throw new DispatchException(e.getMessage());
        } catch (DispatchException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new DispatchException("Falha ao enviar o e-mail: " + e.getMessage());
        }
    }
}
