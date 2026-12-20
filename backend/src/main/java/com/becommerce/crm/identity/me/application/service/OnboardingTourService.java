package com.becommerce.crm.identity.me.application.service;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Tour de boas-vindas, uma vez por usuário (V218), inclusive funcionários convidados depois.
 * Concluído ou pulado: não aparece de novo.
 */
@Service
public class OnboardingTourService {

    private final NamedParameterJdbcTemplate jdbc;

    public OnboardingTourService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public boolean isCompleted(UUID userId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM user_onboarding_tours WHERE user_id = :id",
                new MapSqlParameterSource("id", userId), Integer.class);
        return count != null && count > 0;
    }

    @Transactional
    public void finish(UUID userId, boolean skipped) {
        jdbc.update("""
                INSERT INTO user_onboarding_tours (user_id, completed_at, skipped)
                VALUES (:id, now(), :skipped)
                ON CONFLICT (user_id) DO NOTHING
                """, new MapSqlParameterSource().addValue("id", userId).addValue("skipped", skipped));
    }
}
