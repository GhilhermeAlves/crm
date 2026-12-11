package com.becommerce.crm.communication.omnichannel.application.dto;

/** Situação do arquivo de uma mensagem. */
public enum MediaStatus {
    /** Ainda sendo baixado do provedor. */
    PENDING,
    STORED,
    TOO_LARGE,
    /** A empresa atingiu o limite de armazenamento. */
    NO_SPACE,
    UNAVAILABLE
}
