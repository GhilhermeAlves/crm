package com.becommerce.crm.communication.omnichannel.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WhatsAppTextFormatterTest {

    @Test
    void negritoDuploViraNegritoDoWhatsApp() {
        assertEquals("*Total: R$ 120,00*", WhatsAppTextFormatter.toWhatsApp("**Total: R$ 120,00**"));
    }

    @Test
    void italicoERiscado() {
        assertEquals("_prazo_ e ~velho~", WhatsAppTextFormatter.toWhatsApp("__prazo__ e ~~velho~~"));
    }

    @Test
    void tituloViraLinhaEmNegrito() {
        assertEquals("*Orçamento*\n- Kit: R$ 120,00",
                WhatsAppTextFormatter.toWhatsApp("### **Orçamento**\n- Kit: R$ 120,00"));
    }

    @Test
    void linkMarkdownViraTextoEUrl() {
        assertEquals("Pague aqui: https://pag.example/x?a=1",
                WhatsAppTextFormatter.toWhatsApp("[Pague aqui](https://pag.example/x?a=1)"));
        assertEquals("https://a.b/c", WhatsAppTextFormatter.toWhatsApp("[https://a.b/c](https://a.b/c)"));
    }

    @Test
    void textoComumENegritoSimplesFicamIguais() {
        String text = "Oi! *Promoção* de R$ 30,00 por peça. 2 * 3 = 6.";
        assertEquals(text, WhatsAppTextFormatter.toWhatsApp(text));
        assertNull(WhatsAppTextFormatter.toWhatsApp(null));
    }

    @Test
    void cifraoNoTextoNaoQuebraASubstituicao() {
        assertEquals("*R$ 1.500,00 em $USD*", WhatsAppTextFormatter.toWhatsApp("## R$ 1.500,00 em $USD"));
    }

    @Test
    void enderecoComSublinhadoDuploFicaIntacto() {
        String url = "https://clin3dpro.cloud/cadastro/Ab__cd__Ef_g";
        assertEquals("*Cadastro*: " + url + " _rápido_",
                WhatsAppTextFormatter.toWhatsApp("**Cadastro**: " + url + " __rápido__"));
        assertEquals("Link: " + url, WhatsAppTextFormatter.toWhatsApp("[Link](" + url + ")"));
    }
}
