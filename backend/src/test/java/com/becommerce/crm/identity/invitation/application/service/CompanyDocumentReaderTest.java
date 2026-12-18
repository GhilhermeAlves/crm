package com.becommerce.crm.identity.invitation.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.CompanyPrefill;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentReadResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** PDFs fictícios de teste (sem validade): cartão CNPJ e CNH. */
class CompanyDocumentReaderTest {

    private final CompanyDocumentReader reader = new CompanyDocumentReader();

    @Test
    void readsCnpjCardFromPdf() throws IOException {
        DocumentReadResponse result = reader.read(fixture("cartao-cnpj-teste.pdf"));

        assertEquals("CNPJ_CARD", result.documentType());
        CompanyPrefill c = result.company();
        assertEquals("EMPRESA DE TESTES E HOMOLOGACAO DE SISTEMAS LTDA", c.legalName());
        assertEquals("SANDBOX TECH SOLUTIONS", c.tradingName());
        assertEquals("00.000.000/0001-91", c.cnpj());
        assertEquals("contato.teste@exemplo.com.br", c.email());
        assertEquals("(34) 0000-0000", c.phone());
        assertEquals("00000-000", c.addressZipCode());
        assertEquals("AVENIDA DE HOMOLOGACAO", c.addressStreet());
        assertEquals("1000", c.addressNumber());
        assertEquals("SALA 404 - BLOCO TESTE", c.addressComplement());
        assertEquals("CENTRO DE TESTES", c.addressNeighborhood());
        assertEquals("UBERLANDIA", c.addressCity());
        assertEquals("MG", c.addressState());
    }

    @Test
    void readsNameAndCpfFromCnhPdf() throws IOException {
        DocumentReadResponse result = reader.read(fixture("cnh-documento-teste.pdf"));

        assertEquals("CNH", result.documentType());
        CompanyPrefill c = result.company();
        assertEquals("JOAO DA SILVA TESTE HOMOLOGACAO", c.legalName());
        assertEquals("JOAO DA SILVA TESTE HOMOLOGACAO", c.tradingName());
        assertEquals("000.000.000-00", c.cnpj());
        assertNull(c.addressZipCode());
        assertNull(c.email());
    }

    @Test
    void readsCpfReceiptWithInlineLabels() {
        String text = """
                Receita Federal
                Comprovante de Situação Cadastral no CPF
                Nº do CPF: 111.222.333-44
                Nome: MARIA TESTE DE SOUZA
                Data de Nascimento: 01/01/1990
                Situação Cadastral: REGULAR
                """;

        DocumentReadResponse result = CompanyDocumentParser.parse(text);

        assertEquals("CPF_RECEIPT", result.documentType());
        assertEquals("MARIA TESTE DE SOUZA", result.company().legalName());
        assertEquals("111.222.333-44", result.company().cnpj());
    }

    @Test
    void cnpjCardWithoutTradingNameUsesLegalNameAndSkipsAsterisks() {
        String text = """
                CADASTRO NACIONAL DA PESSOA JURÍDICA
                NÚMERO DE INSCRIÇÃO
                11.222.333/0001-81
                NOME EMPRESARIAL
                CLINICA TESTE LTDA
                TÍTULO DO ESTABELECIMENTO (NOME DE FANTASIA)
                ********
                PORTE
                ME
                COMPLEMENTO
                ********
                TELEFONE
                (11) 1111-1111 / (11) 2222-2222
                """;

        CompanyPrefill c = CompanyDocumentParser.parse(text).company();

        assertEquals("CLINICA TESTE LTDA", c.legalName());
        assertEquals("CLINICA TESTE LTDA", c.tradingName());
        assertNull(c.addressComplement());
        assertEquals("(11) 1111-1111", c.phone());
    }

    @Test
    void unknownDocumentIsNotRecognized() {
        assertNull(CompanyDocumentParser.parse("Nota fiscal de serviço número 123, valor R$ 100,00, sem mais dados."));
    }

    @Test
    void rejectsFileThatIsNotPdf() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> reader.read("não é pdf".getBytes(StandardCharsets.UTF_8)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(CompanyDocumentReader.NOT_PDF, ex.getReason());
    }

    @Test
    void pdfWithoutReadableTextAsksToFillByHand() {
        byte[] broken = "%PDF-1.4\nsem conteúdo".getBytes(StandardCharsets.UTF_8);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> reader.read(broken));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals(CompanyDocumentReader.NO_TEXT, ex.getReason());
    }

    private static byte[] fixture(String name) throws IOException {
        try (InputStream in = CompanyDocumentReaderTest.class.getResourceAsStream("/company-documents/" + name)) {
            if (in == null) {
                throw new IOException("Fixture ausente: " + name);
            }
            return in.readAllBytes();
        }
    }
}
