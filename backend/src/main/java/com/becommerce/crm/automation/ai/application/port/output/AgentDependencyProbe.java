package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.Dependency;

import java.util.Set;
import java.util.UUID;

/** Quais dependências dos templates já estão conectadas para a empresa. */
public interface AgentDependencyProbe {

    Set<Dependency> connected(UUID companyId);
}
