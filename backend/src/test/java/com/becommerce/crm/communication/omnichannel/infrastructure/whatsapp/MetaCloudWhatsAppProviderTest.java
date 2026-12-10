package com.becommerce.crm.communication.omnichannel.infrastructure.whatsapp;

import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MetaCloudWhatsAppProviderTest {

    private static final String BASE_URL = "https://graph.test";

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private MetaCloudWhatsAppProvider provider(Map<String, String> env) {
        return new MetaCloudWhatsAppProvider(BASE_URL + "/", "v25.0", builder, env::get);
    }

    private WhatsAppProvider.SendRequest request(String phoneNumberId, String secretsRef) {
        return new WhatsAppProvider.SendRequest(UUID.randomUUID(), UUID.randomUUID(),
                phoneNumberId, "5511999998888", "Olá!", secretsRef);
    }

    @Test
    void send_devePostarNoPhoneNumberIdComBearerERetornarWamid() {
        server.expect(requestTo(BASE_URL + "/v25.0/123456/messages"))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Bearer token-global"))
                .andExpect(content().json("""
                        {"messaging_product":"whatsapp","recipient_type":"individual","to":"5511999998888",
                         "type":"text","text":{"preview_url":false,"body":"Olá!"}}
                        """))
                .andRespond(withSuccess("{\"messaging_product\":\"whatsapp\",\"contacts\":[{\"wa_id\":\"5511999998888\"}],"
                        + "\"messages\":[{\"id\":\"wamid.OK\"}]}", MediaType.APPLICATION_JSON));

        WhatsAppProvider.SendResult result = provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "token-global"))
                .send(request("123456", null));

        assertEquals("wamid.OK", result.externalMessageId());
        server.verify();
    }

    @Test
    void send_devePreferirTokenDoSecretsRefDoCanal() {
        server.expect(requestTo(BASE_URL + "/v25.0/123456/messages"))
                .andExpect(header("Authorization", "Bearer token-canal"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.C\"}]}", MediaType.APPLICATION_JSON));

        provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "token-global", "META_TOKEN_CLINICA", "token-canal"))
                .send(request("123456", "META_TOKEN_CLINICA"));
        server.verify();
    }

    @Test
    void send_erroHttp_lancaProviderException() {
        server.expect(requestTo(BASE_URL + "/v25.0/123456/messages")).andRespond(withStatus(BAD_REQUEST));

        OmnichannelProviderException e = assertThrows(OmnichannelProviderException.class,
                () -> provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t")).send(request("123456", null)));
        assertEquals("Meta HTTP 400", e.getMessage());
    }

    @Test
    void send_semToken_lancaProviderException() {
        assertThrows(OmnichannelProviderException.class, () -> provider(Map.of()).send(request("123456", null)));
    }

    @Test
    void send_semPhoneNumberId_lancaProviderException() {
        assertThrows(OmnichannelProviderException.class,
                () -> provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t")).send(request(" ", null)));
    }

    @Test
    void sendMedia_sobeOArquivoEMandaOId() {
        server.expect(requestTo(BASE_URL + "/v25.0/123456/media"))
                .andExpect(method(POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("filename=\"laudo.pdf\""),
                        org.hamcrest.Matchers.containsString("application/pdf"))))
                .andRespond(withSuccess("{\"id\":\"M1\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE_URL + "/v25.0/123456/messages"))
                .andExpect(content().json("""
                        {"type":"document","document":{"id":"M1","caption":"Segue","filename":"laudo.pdf"}}
                        """))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.M\"}]}", MediaType.APPLICATION_JSON));

        WhatsAppProvider.SendResult result = provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t"))
                .sendMedia(request("123456", null), new WhatsAppProvider.OutboundMedia(
                        new byte[]{1, 2}, "application/pdf", "laudo.pdf", "Segue"));

        assertEquals("wamid.M", result.externalMessageId());
        server.verify();
    }

    @Test
    void downloadMedia_trocaOIdPeloEnderecoEBaixaComToken() {
        server.expect(requestTo(BASE_URL + "/v25.0/M9"))
                .andRespond(withSuccess("{\"url\":\"https://files.test/x?a=1%2F2\",\"mime_type\":\"audio/ogg\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://files.test/x?a=1%2F2"))
                .andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess(new byte[]{5, 6}, MediaType.APPLICATION_OCTET_STREAM));

        WhatsAppProvider.MediaContent media = provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t"))
                .downloadMedia("123456", "M9", null).orElseThrow();

        assertEquals("audio/ogg", media.mimeType());
        assertEquals(2, media.data().length);
        server.verify();
    }

    @Test
    void sendTemplate_mandaNomeIdiomaECampos() {
        server.expect(requestTo(BASE_URL + "/v25.0/123456/messages"))
                .andExpect(content().json("""
                        {"type":"template","template":{"name":"retorno","language":{"code":"pt_BR"},
                         "components":[{"type":"body","parameters":[{"type":"text","text":"Ana"},
                            {"type":"text","parameter_name":"dia","text":"10h"}]}]}}
                        """))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.T\"}]}", MediaType.APPLICATION_JSON));

        provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t")).sendTemplate(request("123456", null),
                new WhatsAppProvider.TemplateMessage("retorno", "pt_BR", java.util.List.of(
                        new WhatsAppProvider.TemplateParameter(null, "Ana"),
                        new WhatsAppProvider.TemplateParameter("dia", "10h"))));
        server.verify();
    }

    @Test
    void listaDeModelos_segueAsPaginasEMarcaOQueNaoSabemosEnviar() {
        server.expect(requestTo(BASE_URL
                        + "/v25.0/999/message_templates?fields=name,language,status,category,components&limit=100"))
                .andRespond(withSuccess("""
                        {"data":[
                          {"name":"simples","language":"pt_BR","status":"APPROVED","category":"UTILITY","components":[
                            {"type":"HEADER","format":"TEXT","text":"Aviso"},{"type":"BODY","text":"Oi {{1}}"},
                            {"type":"BUTTONS","buttons":[{"type":"QUICK_REPLY","text":"Ok"}]}]},
                          {"name":"com_foto","language":"pt_BR","status":"APPROVED","category":"MARKETING","components":[
                            {"type":"HEADER","format":"IMAGE"},{"type":"BODY","text":"Oi"}]}],
                         "paging":{"next":"https://graph.test/pagina2?after=x%3D"}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://graph.test/pagina2?after=x%3D"))
                .andRespond(withSuccess("""
                        {"data":[{"name":"codigo","language":"pt_BR","status":"APPROVED","category":"AUTHENTICATION",
                          "components":[{"type":"BODY","text":"{{1}}"}]},
                         {"name":"link","language":"pt_BR","status":"PENDING","category":"UTILITY","components":[
                          {"type":"BODY","text":"Veja"},
                          {"type":"BUTTONS","buttons":[{"type":"URL","url":"https://x/{{1}}"}]}]}]}
                        """, MediaType.APPLICATION_JSON));

        var found = provider(Map.of("META_WHATSAPP_ACCESS_TOKEN", "t")).list("999", null);

        assertEquals(java.util.List.of(true, false, false, false), found.stream().map(t -> t.sendable()).toList());
        assertEquals("Oi {{1}}", found.get(0).body());
        server.verify();
    }
}
