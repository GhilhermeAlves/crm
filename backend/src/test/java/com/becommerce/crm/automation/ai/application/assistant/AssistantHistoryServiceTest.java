package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.DecisionRequest;
import com.becommerce.crm.automation.ai.application.dto.AiWalletResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiModelPricingRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.SampleConversation;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.SampleMessage;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.Suggestion;
import com.becommerce.crm.automation.ai.application.service.AiWalletService;
import com.becommerce.crm.automation.ai.domain.AiBudgetExceededException;
import com.becommerce.crm.automation.ai.domain.AiConversationNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiModelPricing;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AssistantHistoryServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();
    private final UUID consent = UUID.randomUUID();
    private final AssistantAccess access = new AssistantAccess(company, user, true, true, true, true, true, true);

    @Mock AssistantStoreRepository store;
    @Mock AiProvider provider;
    @Mock AiModelPricingRepository pricing;
    @Mock AiUsageLedgerRepository ledger;
    @Mock AiWalletService wallet;
    @Mock TenantAuditRecorder auditor;

    private AssistantHistoryService service;

    @BeforeEach
    void setUp() {
        service = new AssistantHistoryService(store, provider, pricing, ledger, wallet, auditor, "gpt-4o-mini");
        when(pricing.find("gpt-4o-mini")).thenReturn(Optional.of(new AiModelPricing("gpt-4o-mini",
                new BigDecimal("0.15"), new BigDecimal("0.60"), new BigDecimal("5.50"))));
        when(store.sample(eq(company), any(), anyInt(), anyInt())).thenReturn(List.of(new SampleConversation(
                UUID.randomUUID(), List.of("Carla"), List.of(new SampleMessage(true, "Oi, é a Carla, 34 99999-0000"),
                        new SampleMessage(false, "Abrimos às 8h")))));
        when(store.startConsent(any(), any(), any(), any(), any(), anyInt(), any())).thenReturn(consent);
        credit(null, null);
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private void credit(String balance, String remaining) {
        when(wallet.summary(company, user)).thenReturn(new AiWalletResponse(company, decimal(balance), null,
                BigDecimal.ZERO, decimal(remaining), null, BigDecimal.ZERO, false, false, BigDecimal.ZERO,
                BigDecimal.ZERO));
    }

    private static BigDecimal decimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    @Test
    void enviaSoTextoAnonimizadoEGravaSugestoesPendentes() {
        when(provider.chatStructured(any())).thenReturn(
                "{\"items\":[{\"question\":\"Que horas abre?\",\"answer\":\"Às 8h, fale com Carla\"},{\"question\":\"\"}]}");

        service.authorize(access, "Ana");

        ArgumentCaptor<AiProvider.ChatRequest> sent = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(provider).chatStructured(sent.capture());
        String text = sent.getValue().messages().get(1).content();
        assertFalse(text.contains("Carla") || text.contains("99999"), text);
        assertTrue(text.contains("Equipe: Abrimos às 8h"));
        verify(store).addSuggestion(company, consent, "Que horas abre?", "Às 8h, fale com [nome]");
        verify(store).finishConsent(eq(company), eq(consent), eq("DONE"), eq(1), any());
        verify(store, never()).addKnowledge(any(), any(), any(), any(), any());
    }

    @Test
    void creditoInsuficienteBloqueiaAntesDeLer() {
        credit("0", "0");

        assertFalse(service.overview(access).enoughCredit());
        assertThrows(AiBudgetExceededException.class, () -> service.authorize(access, "Ana"));
        verify(provider, never()).chatStructured(any());
        verify(store, never()).startConsent(any(), any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void falhaDaLeituraFicaRegistrada() {
        when(provider.chatStructured(any())).thenReturn("isto não é json");

        assertThrows(AiProviderException.class, () -> service.authorize(access, "Ana"));
        verify(store).finishConsent(eq(company), eq(consent), eq("FAILED"), eq(0), any());
    }

    @Test
    void soOAprovadoEntraNaBase() {
        UUID id = UUID.randomUUID();
        when(store.decide(eq(company), eq(id), eq(user), any(Boolean.class)))
                .thenReturn(Optional.of(new Suggestion(id, "Pergunta", "Resposta", null)));

        service.decide(access, id, new DecisionRequest(false, null, null));
        verify(store, never()).addKnowledge(any(), any(), any(), any(), any());

        service.decide(access, id, new DecisionRequest(true, null, " Resposta revisada "));
        verify(store).addKnowledge(company, user, id, "Pergunta", "Resposta revisada");
    }

    @Test
    void sugestaoJaDecididaNaoRepete() {
        when(store.decide(any(), any(), any(), any(Boolean.class))).thenReturn(Optional.empty());
        assertThrows(AiConversationNotFoundException.class,
                () -> service.decide(access, UUID.randomUUID(), new DecisionRequest(true, null, null)));
    }
}
