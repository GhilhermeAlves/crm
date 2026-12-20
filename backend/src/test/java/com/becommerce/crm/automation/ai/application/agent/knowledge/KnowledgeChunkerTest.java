package com.becommerce.crm.automation.ai.application.agent.knowledge;

import com.becommerce.crm.automation.ai.application.agent.knowledge.KnowledgeChunker.Chunk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeChunkerTest {

    private static String paragraph(String word, int words) {
        return IntStream.range(0, words).mapToObj(i -> word + i).collect(Collectors.joining(" ")) + ".";
    }

    @Test
    void textoCurtoViraUmTrechoSo() {
        List<Chunk> chunks = KnowledgeChunker.split("Atendemos de segunda a sexta, das 8h às 18h.");

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).content()).isEqualTo("Atendemos de segunda a sexta, das 8h às 18h.");
        assertThat(chunks.get(0).heading()).isNull();
    }

    @Test
    void vazioNaoRendeTrecho() {
        assertThat(KnowledgeChunker.split("  \n\n ")).isEmpty();
        assertThat(KnowledgeChunker.split(null)).isEmpty();
    }

    @Test
    void documentoLongoChegaAteOFimEmTrechosDentroDoLimite() {
        StringBuilder doc = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            doc.append(paragraph("p" + i + "x", 30)).append("\n\n");
        }
        doc.append("Tabela de preços: limpeza R$ 150,00.");

        List<Chunk> chunks = KnowledgeChunker.split(doc.toString());

        assertThat(chunks.size()).isGreaterThan(5);
        assertThat(chunks).allSatisfy(c -> assertThat(c.content().length()).isLessThanOrEqualTo(KnowledgeChunker.MAX_CHARS));
        assertThat(chunks.get(chunks.size() - 1).content()).contains("limpeza R$ 150,00");
        assertThat(chunks).extracting(Chunk::position).containsExactlyElementsOf(
                IntStream.range(0, chunks.size()).boxed().toList());
    }

    @Test
    void tituloDeSecaoAcompanhaOsTrechosEFicaNoTexto() {
        String doc = "# Formas de pagamento\n\nAceitamos Pix, cartão e boleto.\n\n"
                + "Horários\n\nDe segunda a sexta, das 8h às 18h.";

        List<Chunk> chunks = KnowledgeChunker.split(doc);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0).heading()).isEqualTo("Formas de pagamento");
        assertThat(chunks.get(0).content()).contains("Aceitamos Pix");
        assertThat(chunks.get(1).heading()).isEqualTo("Horários");
        assertThat(chunks.get(1).content()).startsWith("Horários").contains("das 8h às 18h");
    }

    @Test
    void paragrafoGiganteECortadoPorFrasesSemPerderTexto() {
        String huge = paragraph("palavra", 600);

        List<Chunk> chunks = KnowledgeChunker.split(huge);

        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks).allSatisfy(c -> assertThat(c.content().length()).isLessThanOrEqualTo(KnowledgeChunker.MAX_CHARS));
        String joined = chunks.stream().map(Chunk::content).collect(Collectors.joining(" "));
        assertThat(joined).contains("palavra0 ").contains("palavra599.");
    }

    @Test
    void textoDePdfSemLinhaEmBrancoAindaSeparaAsSecoes() {
        String pdf = "Horário de atendimento\n"
                + "Segunda a sexta, das 8h às 19h. Sábado, das 8h às 12h. Não abrimos aos domingos e\n"
                + "feriados.\n"
                + "Serviços e valores\n"
                + "Avaliação tricológica com tricoscopia 60 min R$ 250,00\n"
                + "Formas de pagamento\n"
                + "Aceitamos Pix, dinheiro e cartão.";

        List<Chunk> chunks = KnowledgeChunker.split(pdf);

        assertThat(chunks).extracting(Chunk::heading)
                .containsExactly("Horário de atendimento", "Serviços e valores", "Formas de pagamento");
        assertThat(chunks.get(1).content()).contains("R$ 250,00");
        assertThat(chunks.get(2).content()).contains("Aceitamos Pix");
    }

    @Test
    void linhaDeTabelaOuContinuacaoDeFraseNaoViraTitulo() {
        assertThat(KnowledgeChunker.isInlineHeading("Avaliação tricológica com tricoscopia 60 min R$ 250,00")).isFalse();
        assertThat(KnowledgeChunker.isInlineHeading("feriados e pontos facultativos")).isFalse();
        assertThat(KnowledgeChunker.isInlineHeading("respondidas no próximo horário de funcionamento.")).isFalse();
        assertThat(KnowledgeChunker.isInlineHeading("Cuidados depois das sessões")).isTrue();
    }

    @Test
    void linhaCurtaComPrecoOuFraseNaoEhTitulo() {
        assertThat(KnowledgeChunker.headingOf("R$ 89,90")).isNull();
        assertThat(KnowledgeChunker.headingOf("Atendemos aos sábados.")).isNull();
        assertThat(KnowledgeChunker.headingOf("Qual o horário?")).isNull();
        assertThat(KnowledgeChunker.headingOf("Duas linhas\nnão são título")).isNull();
        assertThat(KnowledgeChunker.headingOf("## Trocas e devoluções")).isEqualTo("Trocas e devoluções");
    }
}
