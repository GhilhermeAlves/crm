-- Parte 2 do fluxo tricológico + exame de sangue enviado pelo paciente:
-- 1. item do catálogo que abre avaliação tricológica;
-- 2. exame ligado ao agendamento e ao exame anterior (reavaliação);
-- 3. parecer da IA sobre o laboratório e o documento enviado.

ALTER TABLE catalog_items ADD COLUMN opens_assessment BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE trichology_assessments
    ADD COLUMN appointment_id UUID REFERENCES appointments(id) ON DELETE SET NULL,
    ADD COLUMN previous_assessment_id UUID REFERENCES trichology_assessments(id) ON DELETE SET NULL,
    ADD COLUMN lab_opinion TEXT,
    ADD COLUMN lab_opinion_at TIMESTAMPTZ,
    ADD COLUMN lab_document_id UUID REFERENCES storage_objects(id) ON DELETE SET NULL;
CREATE INDEX idx_trichology_assessments_appointment ON trichology_assessments (appointment_id)
    WHERE appointment_id IS NOT NULL;

-- "Consulta tricológica e anamnese" já nasce abrindo avaliação (catalog_items tem RLS → por empresa).
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::TEXT, TRUE);
        UPDATE catalog_items SET opens_assessment = TRUE
        WHERE company_id = c.id AND name IN ('Consulta tricológica e anamnese', 'Reavaliação tricológica');
    END LOOP;
    PERFORM set_config('app.current_company_id', '', TRUE);
END $$;
