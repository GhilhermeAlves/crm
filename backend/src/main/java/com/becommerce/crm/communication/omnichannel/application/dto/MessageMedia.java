package com.becommerce.crm.communication.omnichannel.application.dto;

/** Arquivo de uma mensagem, sem o conteúdo. */
public record MessageMedia(String fileName, String mimeType, Long sizeBytes, MediaStatus status) {
}
