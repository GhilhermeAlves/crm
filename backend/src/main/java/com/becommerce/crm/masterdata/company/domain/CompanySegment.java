package com.becommerce.crm.masterdata.company.domain;

/** Segmento de atuação da empresa (V104), definido pelo CRM_ADMIN. */
public enum CompanySegment {
    GENERIC,
    DENTAL,
    OCCUPATIONAL_SAFETY,
    TRICHOLOGY;

    /**
     * Área da saúde com prontuário: só aqui o cliente é paciente (módulo PATIENTS).
     * Nas demais especialidades o cadastro fica como cliente, sem ficha clínica.
     */
    public boolean hasPatients() {
        return this == DENTAL || this == TRICHOLOGY;
    }
}
