package com.becommerce.crm.communication.omnichannel.domain;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Arquivos que a equipe pode enviar. O tipo é descoberto pelo conteúdo: o nome e o tipo
 * informados pelo navegador não bastam.
 */
public final class MediaRules {

    private static final int MB = 1024 * 1024;
    /** Limite da Meta para imagens. */
    public static final int IMAGE_MAX_BYTES = 5 * MB;
    public static final int FILE_MAX_BYTES = 15 * MB;
    /** Acima disso, o arquivo recebido não é guardado. */
    public static final int RECEIVED_MAX_BYTES = 16 * MB;

    public static final String UNSUPPORTED = "Tipo de arquivo não aceito. Envie imagem (JPG ou PNG), PDF, Word, "
            + "Excel, PowerPoint, texto, áudio (MP3, M4A, AAC ou OGG) ou vídeo MP4.";

    private static final String OFFICE = "application/vnd.openxmlformats-officedocument.";
    private static final Map<String, String> ZIP_TYPES = Map.of(
            "docx", OFFICE + "wordprocessingml.document",
            "xlsx", OFFICE + "spreadsheetml.sheet",
            "pptx", OFFICE + "presentationml.presentation");
    private static final Map<String, String> OLE_TYPES = Map.of(
            "doc", "application/msword",
            "xls", "application/vnd.ms-excel",
            "ppt", "application/vnd.ms-powerpoint");
    /** Os únicos que o navegador mostra na própria tela; o resto só é baixado. */
    private static final Set<String> INLINE = Set.of("image/jpeg", "image/png", "image/webp", "image/gif",
            "application/pdf", "audio/mpeg", "audio/mp4", "audio/aac", "audio/ogg", "audio/amr", "video/mp4",
            "video/3gpp");

    private MediaRules() {
    }

    /** Confere conteúdo e tamanho e devolve o tipo real do arquivo. */
    public static String requireSendable(byte[] data, String fileName) {
        if (data == null || data.length == 0) {
            throw new OmnichannelValidationException("O arquivo está vazio.");
        }
        String mime = detect(data, extension(fileName));
        if (mime == null) {
            throw new OmnichannelValidationException(UNSUPPORTED);
        }
        int max = mime.startsWith("image/") ? IMAGE_MAX_BYTES : FILE_MAX_BYTES;
        if (data.length > max) {
            throw new OmnichannelValidationException("O arquivo passa do limite de " + max / MB + " MB.");
        }
        return mime;
    }

    public static MessageType messageType(String mime) {
        if (mime.startsWith("image/")) {
            return MessageType.IMAGE;
        }
        return mime.startsWith("audio/") ? MessageType.AUDIO : MessageType.DOCUMENT;
    }

    /** Tipo sem parâmetros ("audio/ogg; codecs=opus" vira "audio/ogg"). */
    public static String baseType(String mime) {
        return mime == null ? null : mime.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }

    public static boolean canShowInline(String mime) {
        return mime != null && INLINE.contains(baseType(mime));
    }

    private static String detect(byte[] d, String extension) {
        if (starts(d, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (starts(d, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (starts(d, 0, '%', 'P', 'D', 'F', '-')) {
            return "application/pdf";
        }
        if (starts(d, 0, 'P', 'K', 3, 4)) {
            return ZIP_TYPES.get(extension);
        }
        if (starts(d, 0, 0xD0, 0xCF, 0x11, 0xE0)) {
            return OLE_TYPES.get(extension);
        }
        String media = detectMedia(d);
        return media == null && "txt".equals(extension) && isText(d) ? "text/plain" : media;
    }

    private static String detectMedia(byte[] d) {
        if (starts(d, 0, 'O', 'g', 'g', 'S')) {
            return "audio/ogg";
        }
        if (starts(d, 0, 'I', 'D', '3')) {
            return "audio/mpeg";
        }
        if (starts(d, 4, 'f', 't', 'y', 'p') && d.length >= 12) {
            String brand = new String(d, 8, 4, StandardCharsets.US_ASCII).trim();
            return switch (brand) {
                case "M4A" -> "audio/mp4";
                // MOV e HEIC usam o mesmo formato, mas o WhatsApp não os aceita.
                case "isom", "iso2", "iso5", "iso6", "mp41", "mp42", "avc1", "MSNV", "M4V", "dash" -> "video/mp4";
                default -> null;
            };
        }
        if (d.length > 1 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xE0) == 0xE0) {
            // Os bits de camada zerados distinguem o AAC do MP3.
            return (d[1] & 0x06) == 0 ? "audio/aac" : "audio/mpeg";
        }
        return null;
    }

    private static boolean isText(byte[] data) {
        for (byte b : data) {
            if (b == 0) {
                return false;
            }
        }
        return true;
    }

    private static String extension(String fileName) {
        int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean starts(byte[] data, int offset, int... signature) {
        if (data.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((data[offset + i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
