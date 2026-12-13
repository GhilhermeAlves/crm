package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.DependencyView;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.TemplateView;
import com.becommerce.crm.automation.ai.application.port.output.AgentDependencyProbe;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.AgentTemplate;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.Dependency;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * IAs prontas com o status calculado para a empresa: {@code PRONTA_PARA_USO}
 * quando todas as dependências já estão conectadas, senão {@code FALTA_CONECTAR}.
 */
@Service
public class AgentTemplateService {

    public static final String READY = "PRONTA_PARA_USO";
    public static final String MISSING = "FALTA_CONECTAR";

    private final AgentDependencyProbe probe;

    public AgentTemplateService(AgentDependencyProbe probe) {
        this.probe = probe;
    }

    public List<TemplateView> list(UUID companyId) {
        Set<Dependency> connected;
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            connected = probe.connected(companyId);
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clearCompanyId();
            }
        }
        return AgentTemplateCatalog.all().stream().map(t -> view(t, connected)).toList();
    }

    static TemplateView view(AgentTemplate t, Set<Dependency> connected) {
        List<DependencyView> deps = t.dependencies().stream()
                .map(d -> new DependencyView(d.name(), d.label(), connected.contains(d)))
                .toList();
        boolean ready = deps.stream().allMatch(DependencyView::connected);
        String nextName = t.nextTemplateCode() == null ? null
                : AgentTemplateCatalog.find(t.nextTemplateCode()).map(AgentTemplate::name).orElse(null);
        return new TemplateView(t.code(), t.name(), t.category(), t.description(), t.avatarCategory(),
                t.avatarId(), ready ? READY : MISSING, deps, t.rulesConversation(), t.rulesSystem(),
                t.rulesVoice(), t.exampleConversation(), t.nextTemplateCode(), nextName);
    }
}
