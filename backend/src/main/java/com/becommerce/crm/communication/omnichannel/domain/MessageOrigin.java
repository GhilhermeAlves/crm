package com.becommerce.crm.communication.omnichannel.domain;

/** Quem gerou a mensagem: o contato, um atendente, a IA, um fluxo automático ou o sistema. */
public enum MessageOrigin {
    CONTACT,
    AGENT,
    AI,
    FLOW,
    SYSTEM
}
