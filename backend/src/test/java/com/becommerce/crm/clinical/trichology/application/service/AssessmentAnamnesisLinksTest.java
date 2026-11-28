package com.becommerce.crm.clinical.trichology.application.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** O vínculo do exame recém-aberto não pode sumir em silêncio (UPDATE sem linha). */
class AssessmentAnamnesisLinksTest {

    @Test
    void linkFailsLoudlyWhenAssessmentRowIsMissing() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.update(anyString(), any(), any(), any())).thenReturn(0);
        AssessmentAnamnesisLinks links = new AssessmentAnamnesisLinks(jdbc);
        assertThrows(IllegalStateException.class,
                () -> links.link(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    }
}
