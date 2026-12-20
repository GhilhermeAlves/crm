package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogTemplateSeeder;
import com.becommerce.crm.masterdata.company.application.dto.CompanyModulesResponse;
import com.becommerce.crm.masterdata.company.application.dto.UpdateCompanyModulesRequest;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyModulesRepository;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.masterdata.company.domain.CompanyModules;
import com.becommerce.crm.masterdata.company.domain.CompanyNotFoundException;
import com.becommerce.crm.masterdata.company.domain.CompanySegment;
import com.becommerce.crm.masterdata.company.domain.InvalidCompanyModulesException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/**
 * Segmento e módulos por empresa (V104). Qualquer usuário lê os módulos da
 * própria empresa (menu e telas); só o SUPER_ADMIN altera (garantido no
 * controller) ou lê de outra empresa.
 */
@Service
public class CompanyModulesService {

    private final CompanyModulesRepository repository;

    private CatalogTemplateSeeder catalogTemplateSeeder;
    private SegmentStarterSeeder segmentStarterSeeder;

    public CompanyModulesService(CompanyModulesRepository repository) {
        this.repository = repository;
    }

    /** Opcional: carrega a lista de procedimentos do novo segmento no catálogo. */
    @Autowired(required = false)
    public void setCatalogTemplateSeeder(CatalogTemplateSeeder catalogTemplateSeeder) {
        this.catalogTemplateSeeder = catalogTemplateSeeder;
    }

    /** Opcional: cria funil, agenda e automações na primeira vez em uma especialidade. */
    @Autowired(required = false)
    public void setSegmentStarterSeeder(SegmentStarterSeeder segmentStarterSeeder) {
        this.segmentStarterSeeder = segmentStarterSeeder;
    }

    @Transactional(readOnly = true)
    public CompanyModulesResponse get(UUID companyId, UUID requesterCompanyId, boolean isPlatformAdmin) {
        if (!isPlatformAdmin && !companyId.equals(requesterCompanyId)) {
            throw new CrmAccessDeniedException("Você só pode acessar os módulos da sua própria empresa.");
        }
        CompanyModules modules = repository.findByCompanyId(companyId)
                .orElseThrow(() -> new CompanyNotFoundException(companyId));
        return toResponse(companyId, modules, repository.isSegmentLocked(companyId));
    }

    /**
     * Regra (2026-12-19): a especialidade é do cadastro e nunca muda; outra especialidade = outra empresa.
     * Exceção única: a empresa da plataforma (PG AUTOMAÇÃO, segment_locked = false).
     */
    static final String SEGMENT_LOCKED = "A especialidade da empresa não pode ser alterada. "
            + "Para atender outra especialidade, cadastre outra empresa.";

    @Transactional
    public CompanyModulesResponse update(UUID companyId, UpdateCompanyModulesRequest request) {
        CompanySegment segment;
        try {
            segment = CompanySegment.valueOf(request.segment().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidCompanyModulesException("Especialidade inválida: " + request.segment());
        }
        CompanyModules modules = new CompanyModules(segment, CompanyModules.parse(request.enabledModules()));
        CompanySegment previous = repository.findByCompanyId(companyId)
                .map(CompanyModules::segment)
                .orElse(null);
        boolean locked = repository.isSegmentLocked(companyId);
        if (locked && previous != null && previous != segment) {
            throw new InvalidCompanyModulesException(SEGMENT_LOCKED);
        }
        if (!repository.update(companyId, modules)) {
            throw new CompanyNotFoundException(companyId);
        }
        if (catalogTemplateSeeder != null) {
            seedInTenant(companyId, segment, segment != previous);
        }
        return toResponse(companyId, modules, locked);
    }

    /**
     * Carrega a lista do segmento no catálogo. O SUPER_ADMIN altera outra empresa:
     * o catálogo (RLS) precisa do tenant dela.
     */
    private void seedInTenant(UUID companyId, CompanySegment segment, boolean segmentChanged) {
        UUID previousTenant = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            // Segmento novo, ou empresa antiga que nunca recebeu a lista (salvar de novo carrega).
            if (segmentChanged || !catalogTemplateSeeder.hasSegmentProcedures(companyId, segment)) {
                catalogTemplateSeeder.seedProcedures(companyId, segment);
            }
            if (segmentChanged) {
                catalogTemplateSeeder.applySegment(companyId, segment);
                if (segmentStarterSeeder != null) {
                    segmentStarterSeeder.seed(companyId);
                }
            }
        } finally {
            TenantContext.setCompanyId(previousTenant);
        }
    }

    /**
     * Usado pela guarda de módulos. Empresa sem registro não é bloqueada aqui:
     * o próprio endpoint responde 404/403 pelas regras de acesso dele.
     */
    @Transactional(readOnly = true)
    public boolean isEnabled(UUID companyId, CompanyModule module) {
        return repository.findByCompanyId(companyId)
                .map(m -> m.isEnabled(module))
                .orElse(true);
    }

    /** Segmento da empresa (GENERIC quando não há registro). */
    @Transactional(readOnly = true)
    public CompanySegment segmentOf(UUID companyId) {
        return repository.findByCompanyId(companyId).map(CompanyModules::segment).orElse(CompanySegment.GENERIC);
    }

    private static CompanyModulesResponse toResponse(UUID companyId, CompanyModules modules, boolean locked) {
        return new CompanyModulesResponse(companyId.toString(), modules.segment().name(),
                modules.orderedModules().stream().map(Enum::name).toList(), locked);
    }
}
