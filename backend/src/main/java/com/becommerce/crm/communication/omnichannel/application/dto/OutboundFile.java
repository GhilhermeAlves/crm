package com.becommerce.crm.communication.omnichannel.application.dto;

/** Arquivo escolhido pela equipe para enviar ao cliente. */
public record OutboundFile(byte[] data, String fileName, String caption) {
}
