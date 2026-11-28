-- Parte 3 do fluxo tricológico: plano de tratamento sugerido no exame vira orçamento.
ALTER TABLE trichology_assessments
    ADD COLUMN treatment_budget_id UUID REFERENCES budgets(id) ON DELETE SET NULL,
    ADD COLUMN treatment_plan JSONB;
