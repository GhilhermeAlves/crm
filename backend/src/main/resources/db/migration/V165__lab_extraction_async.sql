-- Leitura do exame enviado em segundo plano: a IA pode levar mais que o tempo do gateway.
ALTER TABLE trichology_assessments
    ADD COLUMN lab_extraction_status VARCHAR(20),
    ADD COLUMN lab_extraction JSONB;
ALTER TABLE trichology_assessments ADD CONSTRAINT ck_trichology_lab_extraction_status
    CHECK (lab_extraction_status IS NULL OR lab_extraction_status IN ('PENDING', 'DONE', 'FAILED'));
