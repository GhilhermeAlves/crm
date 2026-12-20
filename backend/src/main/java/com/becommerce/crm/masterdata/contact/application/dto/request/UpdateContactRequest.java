package com.becommerce.crm.masterdata.contact.application.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Atualização parcial de contato: campos {@code null} não são alterados. Para
 * <b>limpar</b> um campo de texto, envie string vazia ({@code ""}), que o serviço
 * converte em {@code null}.
 */
public record UpdateContactRequest(
        @Size(max = 100) String firstName,
        @Size(max = 100) String lastName,
        @Email @Size(max = 255) String email,
        @Size(max = 20) String phone,
        @Size(max = 20) String mobile,
        @Size(max = 500) String notes,
        LocalDate birthDate,
        @Size(max = 14) String cpf,
        @Size(max = 20) String rg,
        @Size(max = 20) String rgIssuer,
        @Size(max = 20) String gender,
        @Size(max = 30) String maritalStatus,
        @Size(max = 20) String professionalStatus,
        @Size(max = 10) String zipCode,
        @Size(max = 160) String street,
        @Size(max = 20) String addressNumber,
        @Size(max = 80) String addressComplement,
        @Size(max = 80) String neighborhood,
        @Size(max = 80) String city,
        @Pattern(regexp = "^[A-Z]{2}$|^$", message = "UF deve ter 2 letras maiúsculas.")
        @Size(max = 2) String state,
        @Size(max = 80) String healthPlan,
        @Size(max = 40) String healthPlanNumber,
        @Size(max = 40) String recordNumber,
        @Size(max = 80) String referralSource,
        Boolean hasGuardian,
        @Size(max = 160) String guardianName,
        @Size(max = 14) String guardianCpf,
        @Size(max = 20) String guardianPhone,
        /** {@code true} volta a permitir e-mails (limpa "não recebe e-mails"). */
        Boolean emailOptIn) {

    /** Sem o "voltar a receber e-mails" (chamadas anteriores). */
    public UpdateContactRequest(String firstName, String lastName, String email, String phone,
                                String mobile, String notes, LocalDate birthDate, String cpf,
                                String rg, String rgIssuer, String gender, String maritalStatus,
                                String professionalStatus, String zipCode, String street,
                                String addressNumber, String addressComplement, String neighborhood,
                                String city, String state, String healthPlan, String healthPlanNumber,
                                String recordNumber, String referralSource, Boolean hasGuardian,
                                String guardianName, String guardianCpf, String guardianPhone) {
        this(firstName, lastName, email, phone, mobile, notes, birthDate, cpf, rg, rgIssuer, gender,
                maritalStatus, professionalStatus, zipCode, street, addressNumber, addressComplement,
                neighborhood, city, state, healthPlan, healthPlanNumber, recordNumber, referralSource,
                hasGuardian, guardianName, guardianCpf, guardianPhone, null);
    }
}
