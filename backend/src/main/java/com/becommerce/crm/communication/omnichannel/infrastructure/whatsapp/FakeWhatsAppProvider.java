package com.becommerce.crm.communication.omnichannel.infrastructure.whatsapp;

import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Provider fake de WhatsApp para desenvolvimento/simulação (Sprint 16, FASE 4/24).
 * NÃO faz chamadas externas: apenas gera um identificador externo sintético.
 * Ativo somente quando {@code omnichannel.whatsapp.provider=fake} (default).
 * Em produção, o adapter da Evolution API (EvolutionWhatsAppProvider)
 * implementa a mesma porta {@link WhatsAppProvider}, selecionado por config
 * ({@code omnichannel.whatsapp.provider=evolution}) — sem ambiguidade de beans.
 */
@Service
@ConditionalOnProperty(name = "omnichannel.whatsapp.provider", havingValue = "fake", matchIfMissing = true)
public class FakeWhatsAppProvider implements WhatsAppProvider {

    private static final AtomicLong SEQ = new AtomicLong(1_000_000L);

    @Override
    public SendResult send(SendRequest request) {
        String wamid = "FAKE_" + request.phoneNumberId() + "_" + SEQ.getAndIncrement();
        return new SendResult(wamid);
    }

    @Override
    public SendResult sendMedia(SendRequest request, OutboundMedia media) {
        return send(request);
    }

    @Override
    public String providerName() {
        return "FAKE";
    }
}
