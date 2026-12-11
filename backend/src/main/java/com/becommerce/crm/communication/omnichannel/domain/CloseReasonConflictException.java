package com.becommerce.crm.communication.omnichannel.domain;

/** Já existe um motivo de finalização com esse nome na empresa. */
public class CloseReasonConflictException extends OmnichannelConflictException {

    public CloseReasonConflictException(String name) {
        super("Já existe um motivo chamado \"" + name + "\".");
    }
}
