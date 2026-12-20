package com.becommerce.crm.masterdata.company.application.dto;

import java.util.List;

/** {@code segmentLocked}: a especialidade nunca muda (V217); só a empresa da plataforma fica livre. */
public record CompanyModulesResponse(String companyId, String segment, List<String> enabledModules,
                                     boolean segmentLocked) {
}
