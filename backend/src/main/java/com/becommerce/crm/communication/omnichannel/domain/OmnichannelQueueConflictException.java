package com.becommerce.crm.communication.omnichannel.domain;

/** Já existe uma fila com esse nome na empresa. */
public class OmnichannelQueueConflictException extends RuntimeException {

    public OmnichannelQueueConflictException(String name) {
        super("Já existe uma fila chamada \"" + name + "\".");
    }
}
