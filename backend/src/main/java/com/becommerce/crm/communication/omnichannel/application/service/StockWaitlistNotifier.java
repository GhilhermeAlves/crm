package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.StockWaitlistRepository;
import com.becommerce.crm.masterdata.inventory.domain.event.StockReplenishedEvent;
import com.becommerce.crm.sales.followup.application.dto.FollowUpRequest;
import com.becommerce.crm.sales.followup.application.port.in.FollowUpUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Produto voltou ao estoque: cada conversa da lista "avise quando chegar" recebe um follow-up
 * imediato pelo WhatsApp. Quem quer mais do que o novo saldo continua na lista.
 */
@Service
public class StockWaitlistNotifier {

    private static final Logger log = LoggerFactory.getLogger(StockWaitlistNotifier.class);

    private final StockWaitlistRepository waitlist;
    private final FollowUpUseCase followUps;

    public StockWaitlistNotifier(StockWaitlistRepository waitlist, FollowUpUseCase followUps) {
        this.waitlist = waitlist;
        this.followUps = followUps;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onReplenished(StockReplenishedEvent event) {
        try {
            notifyWaiting(event);
        } catch (RuntimeException e) {
            log.warn("[STOCK] falha ao avisar a lista de espera (company={}, item={}): {}",
                    event.companyId(), event.itemId(), e.getMessage());
        }
    }

    /** Devolve quantas conversas foram avisadas. */
    int notifyWaiting(StockReplenishedEvent event) {
        UUID companyId = event.companyId();
        List<StockWaitlistRepository.Entry> entries;
        try {
            TenantContext.setCompanyId(companyId);
            entries = waitlist.pending(companyId, event.itemId());
        } finally {
            TenantContext.clear();
        }
        int notified = 0;
        for (StockWaitlistRepository.Entry entry : entries) {
            if (entry.quantity() != null && entry.quantity() > event.newQuantity()) {
                continue;
            }
            try {
                UUID key = UUID.nameUUIDFromBytes(("stock-waitlist:" + entry.id())
                        .getBytes(StandardCharsets.UTF_8));
                followUps.create(companyId, new FollowUpRequest(entry.conversationId(),
                        message(event.itemName(), entry.quantity()), LocalDateTime.now(), key, null));
                TenantContext.setCompanyId(companyId);
                waitlist.markNotified(companyId, entry.id());
                notified++;
            } catch (RuntimeException e) {
                // Ex.: conversa com atendimento humano: fica na lista para a próxima entrada.
                log.info("[STOCK] aviso não agendado (company={}, conversation={}): {}", companyId,
                        entry.conversationId(), e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
        if (notified > 0) {
            log.info("[STOCK] {} aviso(s) de volta ao estoque agendado(s) (company={}, item={})", notified,
                    companyId, event.itemId());
        }
        return notified;
    }

    static String message(String itemName, Integer quantity) {
        String amount = quantity == null ? "" : " (as " + quantity + " unidades que você queria)";
        return "Oi! Boa notícia: " + itemName + " voltou ao estoque" + amount
                + ". Quer seguir com o pedido?";
    }
}
