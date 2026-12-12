package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiFileReaderTest {

    private final AiMediaProvider media = mock(AiMediaProvider.class);
    private final AiFileReader reader = new AiFileReader(media);

    @Test
    void imagem_vaiParaALeituraDaIa() {
        when(media.describe(any(), eq("image/png"), eq("foto.png"), anyString())).thenReturn("  Recibo de R$ 50  ");
        assertEquals("Recibo de R$ 50", reader.read(new byte[] {1, 2}, "image/png", "foto.png"));
    }

    @Test
    void pdfSemTexto_tambemVaiParaAIa() {
        when(media.describe(any(), eq("application/pdf"), eq("scan.pdf"), anyString())).thenReturn("Laudo escaneado");
        assertEquals("Laudo escaneado", reader.read("não é pdf".getBytes(), "application/pdf", "scan.pdf"));
    }

    @Test
    void recusaTipoVazioEGrande() {
        assertThrows(ResponseStatusException.class, () -> reader.read(new byte[] {1}, "text/plain", "a.txt"));
        assertThrows(ResponseStatusException.class, () -> reader.read(new byte[0], "image/png", "a.png"));
        byte[] big = new byte[(int) AiFileReader.MAX_BYTES + 1];
        assertThrows(ResponseStatusException.class, () -> reader.read(big, "image/png", "a.png"));
    }

    @Test
    void textoLongoECortado_eNomeNaoQuebraAMarca() {
        when(media.describe(any(), any(), any(), anyString())).thenReturn("x".repeat(AiFileReader.MAX_CHARS + 50));
        String read = reader.read(new byte[] {1}, "image/jpeg", "a.jpg");
        assertTrue(read.endsWith("[… arquivo cortado]"));
        assertEquals("Analise este arquivo.\n\n[Arquivo: nota  fiscal.pdf]\nconteúdo",
                AiFileReader.compose(" ", "nota]\nfiscal.pdf", "conteúdo"));
    }
}
