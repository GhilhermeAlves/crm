-- V193__contact_profile_company_job.sql
-- Empresa onde o cliente trabalha e o cargo dele, na ficha de relacionamento (V181).
-- Texto livre: o cliente é pessoa física; não é o cadastro de empresa (pessoa jurídica).
ALTER TABLE contact_profiles
    ADD COLUMN company_name VARCHAR(150),
    ADD COLUMN job_title    VARCHAR(100);
