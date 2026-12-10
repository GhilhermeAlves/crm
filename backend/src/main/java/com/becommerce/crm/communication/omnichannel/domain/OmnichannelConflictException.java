package com.becommerce.crm.communication.omnichannel.domain;

/** Já existe um cadastro igual; a mensagem é mostrada ao usuário. */
public class OmnichannelConflictException extends RuntimeException {

    public OmnichannelConflictException(String message) {
        super(message);
    }
}
