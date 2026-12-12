package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lê um PDF ou uma imagem enviada ao Léo e devolve o conteúdo em texto, para
 * entrar na pergunta. PDF digital usa o próprio texto; foto e PDF escaneado vão
 * para a leitura por imagem da IA. Nada é gravado aqui.
 */
@Service
public class AiFileReader {

    static final Set<String> ACCEPTED = Set.of("application/pdf", "image/jpeg", "image/png", "image/webp");
    static final long MAX_BYTES = 10L * 1024 * 1024;
    /** Teto do texto que vai ao modelo: documentos longos entram resumidos pelo começo. */
    static final int MAX_CHARS = 12_000;
    static final int MAX_PAGES = 30;

    private static final String INSTRUCTION = "Transcreva fielmente todo o texto legível deste arquivo e, "
            + "em seguida, descreva em português o que mais for relevante (tabelas, imagens, assinaturas, "
            + "carimbos). Não invente o que não estiver visível.";

    private final AiMediaProvider media;

    public AiFileReader(AiMediaProvider media) {
        this.media = media;
    }

    public String read(byte[] data, String mimeType, String fileName) {
        String type = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (!ACCEPTED.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie PDF, JPG, PNG ou WEBP.");
        }
        if (data == null || data.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo está vazio.");
        }
        if (data.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo passa de 10 MB.");
        }
        String text = "application/pdf".equals(type) ? pdfText(data) : null;
        if (text == null) {
            text = media.describe(data, type, fileName, INSTRUCTION);
        }
        return limit(text == null ? "" : text.strip());
    }

    /** Pergunta que o Léo recebe: o que o usuário escreveu e, depois, o conteúdo do arquivo. */
    public static String compose(String question, String fileName, String content) {
        String ask = question == null || question.isBlank() ? "Analise este arquivo." : question.strip();
        return ask + "\n\n" + FILE_MARK + safeName(fileName) + "]\n" + content;
    }

    /** Marca que separa a pergunta do conteúdo do arquivo (o frontend mostra só o nome). */
    public static final String FILE_MARK = "[Arquivo: ";

    static String safeName(String fileName) {
        String name = fileName == null || fileName.isBlank() ? "arquivo" : fileName.strip();
        return name.replaceAll("[\\r\\n\\]]", " ");
    }

    static String limit(String text) {
        return text.length() <= MAX_CHARS ? text : text.substring(0, MAX_CHARS) + "\n[… arquivo cortado]";
    }

    /** Texto do PDF, ou {@code null} se for escaneado/sem texto. */
    static String pdfText(byte[] data) {
        try {
            com.lowagie.text.pdf.PdfReader reader = new com.lowagie.text.pdf.PdfReader(data);
            try {
                var extractor = new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= Math.min(reader.getNumberOfPages(), MAX_PAGES); i++) {
                    sb.append(extractor.getTextFromPage(i)).append('\n');
                    if (sb.length() > MAX_CHARS) {
                        break;
                    }
                }
                String t = sb.toString().strip();
                return t.length() >= 40 ? t : null;
            } finally {
                reader.close();
            }
        } catch (Exception | LinkageError e) {
            return null;
        }
    }
}
