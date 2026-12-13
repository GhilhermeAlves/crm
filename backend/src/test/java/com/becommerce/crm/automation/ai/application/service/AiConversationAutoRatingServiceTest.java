package com.becommerce.crm.automation.ai.application.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AiConversationAutoRatingServiceTest {

    @Test
    void parsesTheFourScoresAndSummary() {
        Optional<AiConversationAutoRatingService.Scores> scores = AiConversationAutoRatingService.parse("""
                clareza: 4
                Assertividade: 5
                objetividade : 3
                utilidade: 2
                resumo: Respondeu rápido, mas não deixou o próximo passo claro.""");

        assertThat(scores).isPresent();
        assertThat(scores.get().clarity()).isEqualTo(4);
        assertThat(scores.get().assertiveness()).isEqualTo(5);
        assertThat(scores.get().objectivity()).isEqualTo(3);
        assertThat(scores.get().helpfulness()).isEqualTo(2);
        assertThat(scores.get().summary()).startsWith("Respondeu rápido");
    }

    @Test
    void rejectsAnswerMissingACriterion() {
        assertThat(AiConversationAutoRatingService.parse("clareza: 4\nassertividade: 5\nutilidade: 2")).isEmpty();
    }

    @Test
    void rejectsOutOfRangeOrBlank() {
        assertThat(AiConversationAutoRatingService.parse("clareza: 9\nassertividade: 5\n"
                + "objetividade: 3\nutilidade: 2")).isEmpty();
        assertThat(AiConversationAutoRatingService.parse("  ")).isEmpty();
        assertThat(AiConversationAutoRatingService.parse(null)).isEmpty();
    }
}
