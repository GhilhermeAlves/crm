package com.becommerce.crm.identity.invitation.application.service;

import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentReadResponse;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lê o PDF do cartão CNPJ, da CNH ou do comprovante de CPF no modal de convite
 * e devolve os campos da empresa para o dono conferir. Só o texto do PDF, sem
 * IA: PDF escaneado ou foto não tem texto e é recusado com aviso. O arquivo
 * não é gravado nem sai do servidor.
 */
@Service
public class CompanyDocumentReader {

    static final long MAX_BYTES = 10L * 1024 * 1024;
    static final int MAX_PAGES = 5;

    static final String NOT_PDF = "Envie o documento em PDF.";
    static final String NO_TEXT = "Não consegui ler este PDF: ele parece escaneado ou é uma foto. "
            + "Preencha os campos à mão.";
    static final String UNKNOWN = "Não reconheci este documento. Envie o cartão CNPJ, a CNH ou o "
            + "comprovante de CPF em PDF.";

    public DocumentReadResponse read(byte[] data) {
        if (data == null || data.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo está vazio.");
        }
        if (data.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo passa de 10 MB.");
        }
        if (!isPdf(data)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, NOT_PDF);
        }
        String text = pdfText(data);
        if (text == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, NO_TEXT);
        }
        DocumentReadResponse result = CompanyDocumentParser.parse(text);
        if (result == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, UNKNOWN);
        }
        return result;
    }

    /** Pelo conteúdo, não pelo nome nem pelo tipo informado pelo navegador. */
    static boolean isPdf(byte[] data) {
        return data.length >= 5 && data[0] == '%' && data[1] == 'P' && data[2] == 'D' && data[3] == 'F'
                && data[4] == '-';
    }

    /** Texto das primeiras páginas, ou {@code null} se o PDF não tiver texto. */
    static String pdfText(byte[] data) {
        try {
            PdfReader reader = new PdfReader(data);
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= Math.min(reader.getNumberOfPages(), MAX_PAGES); i++) {
                    sb.append(extractor.getTextFromPage(i)).append('\n');
                }
                String text = sb.toString().strip();
                return text.length() >= 40 ? text : null;
            } finally {
                reader.close();
            }
        } catch (Exception | LinkageError e) {
            return null;
        }
    }
}
