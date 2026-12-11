package com.becommerce.crm.communication.omnichannel.domain;

/** Pedido inválido na caixa de entrada; a mensagem é mostrada ao usuário. */
public class OmnichannelValidationException extends RuntimeException {

    public OmnichannelValidationException(String message) {
        super(message);
    }
}
