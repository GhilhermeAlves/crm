package com.becommerce.crm.masterdata.anamnesis.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnamnesisTrichologyTemplateTest {

    @Test
    void buildsTheDefaultHairModelWithItsBindings() {
        UUID company = UUID.randomUUID();
        AnamnesisTemplateDraft draft = AnamnesisTrichologyTemplate.build(company, null);

        assertTrue(draft.model().isDefault());
        assertEquals(company, draft.model().getCompanyId());
        assertEquals(7, draft.sections().size());
        List<AnamnesisBinding> bindings = draft.sections().stream()
                .flatMap(s -> s.questions().stream())
                .map(q -> q.question().getBinding())
                .filter(b -> b != null)
                .toList();
        assertTrue(bindings.contains(AnamnesisBinding.TRICHO_CHIEF_COMPLAINT));
        assertTrue(bindings.contains(AnamnesisBinding.TRICHO_PATTERN));
        assertEquals(bindings.size(), bindings.stream().distinct().count());
    }
}
