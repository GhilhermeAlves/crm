-- Exame do couro cabeludo estruturado, tug test e escala de classificação (Norwood/Ludwig/Sinclair).
ALTER TABLE trichology_assessments
    ADD COLUMN scalp_exam JSONB;
