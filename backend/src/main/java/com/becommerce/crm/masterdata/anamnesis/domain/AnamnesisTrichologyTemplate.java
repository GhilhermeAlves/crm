package com.becommerce.crm.masterdata.anamnesis.domain;

import com.becommerce.crm.masterdata.anamnesis.domain.AnamnesisTemplateDraft.QuestionDraft;
import com.becommerce.crm.masterdata.anamnesis.domain.AnamnesisTemplateDraft.SectionDraft;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Modelo inicial das empresas de Tricologia, lido de {@code anamnesis/trichology.json}. Como o
 * odontológico ({@link AnamnesisDefaultTemplate}), é só o ponto de partida: a empresa edita o seu.
 */
public final class AnamnesisTrichologyTemplate {

    private static final String RESOURCE = "/anamnesis/trichology.json";

    private AnamnesisTrichologyTemplate() {}

    public static AnamnesisTemplateDraft build(UUID companyId, UUID createdBy) {
        JsonNode root = read();
        UUID modelId = UUID.randomUUID();
        List<SectionDraft> sections = new ArrayList<>();
        for (JsonNode s : root.path("sections")) {
            AnamnesisSection section = AnamnesisSection.create(UUID.randomUUID(), modelId, companyId,
                    s.path("title").asText(), s.path("professional").asBoolean(), sections.size());
            List<QuestionDraft> questions = new ArrayList<>();
            for (JsonNode q : s.path("questions")) {
                questions.add(question(companyId, modelId, section.getId(), q, questions.size()));
            }
            sections.add(new SectionDraft(section, questions));
        }
        return new AnamnesisTemplateDraft(AnamnesisModel.createDefault(modelId, companyId,
                root.path("name").asText(), root.path("description").asText(), createdBy), sections);
    }

    private static QuestionDraft question(UUID companyId, UUID modelId, UUID sectionId, JsonNode q, int order) {
        AnamnesisBinding binding = q.hasNonNull("binding")
                ? AnamnesisBinding.valueOf(q.path("binding").asText()) : null;
        AnamnesisQuestion question = AnamnesisQuestion.create(UUID.randomUUID(), sectionId, modelId, companyId,
                q.path("text").asText(), AnamnesisQuestionType.valueOf(q.path("type").asText()),
                q.path("required").asBoolean(), false, false, null, AnamnesisComplementTrigger.YES, null,
                order, binding);
        List<AnamnesisQuestionOption> options = new ArrayList<>();
        for (JsonNode o : q.path("options")) {
            options.add(AnamnesisQuestionOption.create(UUID.randomUUID(), question.getId(), companyId,
                    o.path(0).asText(), o.path(1).asText(), options.size()));
        }
        return new QuestionDraft(question, options);
    }

    private static JsonNode read() {
        try (InputStream in = AnamnesisTrichologyTemplate.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Recurso ausente: " + RESOURCE);
            }
            return new ObjectMapper().readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
