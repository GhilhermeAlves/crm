package com.becommerce.crm.automation.ai.infrastructure.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class KnowledgeJdbcRepositoryTest {

    @Test
    void sanitizeKeepsOnlyWordsAndNumbers() {
        assertThat(KnowledgeJdbcRepository.sanitize("oi, tudo bem?")).isEqualTo("oi tudo bem");
        assertThat(KnowledgeJdbcRepository.sanitize("preço & | ! ( ) 'água' 2ª via")).isEqualTo("preço água 2ª via");
        assertThat(KnowledgeJdbcRepository.sanitize("?!... :-)")).isEmpty();
        assertThat(KnowledgeJdbcRepository.sanitize(null)).isEmpty();
    }

    @Test
    void blankOrPunctuationOnlyQueryNeverHitsTheDatabase() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        KnowledgeJdbcRepository repo = new KnowledgeJdbcRepository(jdbc);

        assertThat(repo.search(UUID.randomUUID(), null, "   ", 4)).isEmpty();
        assertThat(repo.search(UUID.randomUUID(), null, "?!...", 4)).isEmpty();
        verifyNoInteractions(jdbc);
    }
}
