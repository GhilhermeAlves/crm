package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.masterdata.company.application.dto.*;
import com.becommerce.crm.masterdata.company.application.port.input.CompanyUseCase;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyModulesRepository;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import com.becommerce.crm.masterdata.company.application.port.output.CompanySettingsRepository;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.identity.application.port.output.RoleRepository;
import com.becommerce.crm.identity.application.port.output.UserRepository;
import com.becommerce.crm.identity.application.port.output.UserRoleRepository;
import com.becommerce.crm.identity.membership.application.port.output.MembershipRepository;
import com.becommerce.crm.automation.workflow.application.service.WorkflowTemplateSeeder;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogTemplateSeeder;
import com.becommerce.crm.sales.scheduling.application.service.SchedulingTemplateSeeder;
import com.becommerce.crm.masterdata.company.domain.*;
import com.becommerce.crm.masterdata.company.domain.event.CompanyCreatedEvent;
import com.becommerce.crm.masterdata.company.domain.event.CompanyDeletedEvent;
import com.becommerce.crm.masterdata.company.domain.event.CompanyUpdatedEvent;
import com.becommerce.crm.identity.domain.Role;
import com.becommerce.crm.identity.domain.User;
import com.becommerce.crm.identity.domain.UserRole;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.identity.domain.valueobject.RoleName;
import com.becommerce.crm.identity.membership.domain.Membership;
import com.becommerce.crm.identity.infrastructure.persistence.RoleSeedService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CompanyService implements CompanyUseCase {


    private final CompanyRepository companyRepository;
    private final CompanySettingsRepository companySettingsRepository;
    private final EventPublisher eventPublisher;
    private final RoleSeedService roleSeedService;
    private final MembershipRepository membershipRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final CompanyQuotaService quotaService;
    private final WorkflowTemplateSeeder workflowTemplateSeeder;
    private final CompanyModulesRepository companyModulesRepository;
    private final CatalogTemplateSeeder catalogTemplateSeeder;
    private final SchedulingTemplateSeeder schedulingTemplateSeeder;

    public CompanyService(CompanyRepository companyRepository,
                          CompanySettingsRepository companySettingsRepository,
                          EventPublisher eventPublisher,
                          RoleSeedService roleSeedService,
                          MembershipRepository membershipRepository,
                          RoleRepository roleRepository,
                          UserRoleRepository userRoleRepository,
                          UserRepository userRepository,
                          CompanyQuotaService quotaService,
                          WorkflowTemplateSeeder workflowTemplateSeeder,
                          CompanyModulesRepository companyModulesRepository,
                          CatalogTemplateSeeder catalogTemplateSeeder,
                          SchedulingTemplateSeeder schedulingTemplateSeeder) {
        this.companyRepository = companyRepository;
        this.companySettingsRepository = companySettingsRepository;
        this.eventPublisher = eventPublisher;
        this.roleSeedService = roleSeedService;
        this.membershipRepository = membershipRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userRepository = userRepository;
        this.quotaService = quotaService;
        this.workflowTemplateSeeder = workflowTemplateSeeder;
        this.companyModulesRepository = companyModulesRepository;
        this.catalogTemplateSeeder = catalogTemplateSeeder;
        this.schedulingTemplateSeeder = schedulingTemplateSeeder;
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyResponse getCompanyById(UUID id, UUID requesterCompanyId, boolean isPlatformAdmin) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
        assertCompanyAccess(id, requesterCompanyId, isPlatformAdmin);
        return mapToResponse(company);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyUsageResponse getCompanyUsage(UUID id, UUID requesterCompanyId, boolean isPlatformAdmin) {
        companyRepository.findById(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
        assertCompanyAccess(id, requesterCompanyId, isPlatformAdmin);
        return quotaService.usage(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanySummaryResponse> listCompanies(UUID requesterCompanyId, boolean isPlatformAdmin) {
        if (isPlatformAdmin) {
            return companyRepository.findAll()
                    .stream()
                    .map(this::mapToSummary)
                    .toList();
        }
        return companyRepository.findById(requesterCompanyId)
                .map(company -> List.of(mapToSummary(company)))
                .orElseGet(List::of);
    }

    @Override
    @Transactional
    public CompanyResponse createCompany(CreateCompanyRequest request, UUID creatorUserId) {
        // Documento opcional (CNPJ ou CPF): em branco vira NULL e não colide no índice único.
        String cnpj = request.cnpj() == null || request.cnpj().isBlank() ? null : request.cnpj().trim();
        if (cnpj != null && companyRepository.existsByCnpj(cnpj)) {
            throw new CompanyAlreadyExistsException("CNPJ", cnpj);
        }
        if (companyRepository.existsByEmail(request.email())) {
            throw new CompanyAlreadyExistsException("email", request.email());
        }

        CompanyPlan plan = CompanyPlan.valueOf(request.plan().toUpperCase());
        int maxUsers = request.maxUsers() != null ? request.maxUsers() : plan.defaultMaxUsers();
        int maxStorageMb = request.maxStorageMb() != null ? request.maxStorageMb() : plan.defaultMaxStorageMb();
        int maxContacts = request.maxContacts() != null ? request.maxContacts() : plan.defaultMaxContacts();
        String addressCountry = request.addressCountry() != null ? request.addressCountry() : "Brasil";

        Company company = Company.create(
                request.legalName(),
                request.tradingName(),
                cnpj,
                request.stateRegistration(),
                request.municipalRegistration(),
                request.email(),
                request.phone(),
                request.website(),
                request.addressZipCode(),
                request.addressStreet(),
                request.addressNumber(),
                request.addressComplement(),
                request.addressNeighborhood(),
                request.addressCity(),
                request.addressState(),
                addressCountry,
                plan,
                maxUsers,
                maxStorageMb,
                maxContacts,
                request.logoUrl(),
                request.notes()
        );

        CompanyModules modules = initialModules(request);
        Company saved = companyRepository.save(company);

        companyModulesRepository.update(saved.getId(), modules);

        provisionNewCompany(saved.getId(), creatorUserId, modules.segment());
        eventPublisher.publish(CompanyCreatedEvent.create(saved));
        return mapToResponse(saved);
    }

    /** Segmento e módulos escolhidos pelo SUPER_ADMIN; sem escolha, GENERIC com todos os módulos. */
    private static CompanyModules initialModules(CreateCompanyRequest request) {
        CompanySegment segment = CompanySegment.GENERIC;
        if (request.segment() != null && !request.segment().isBlank()) {
            try {
                segment = CompanySegment.valueOf(request.segment().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new InvalidCompanyModulesException("Especialidade inválida: " + request.segment());
            }
        }
        var modules = request.enabledModules() == null
                ? EnumSet.allOf(CompanyModule.class)
                : CompanyModules.parse(request.enabledModules());
        if (request.enabledModules() == null && segment != CompanySegment.TRICHOLOGY) {
            modules = EnumSet.copyOf(modules);
            modules.remove(CompanyModule.TRICHOLOGY); // módulo exclusivo das clínicas de tricologia
        }
        return new CompanyModules(segment, modules);
    }

    /**
     * Provisionamento transacional de uma empresa recém-criada, espelhando o
     * onboarding (8.3): seed dos papéis RBAC padrão, membership OWNER do criador,
     * atribuição do papel CRM_ADMIN e concessão de acesso ao CRM. Garante que uma
     * empresa nova NUNCA termine parcialmente provisionada (sem roles/membros).
     */
    private void provisionNewCompany(UUID companyId, UUID creatorUserId, CompanySegment segment) {
        try {
            TenantContext.setCompanyId(companyId);

            // 1. Seed dos papéis padrão (CRM_ADMIN, ADMIN, MANAGER, AGENT, VIEWER).
            roleSeedService.seedRoles(companyId);

            // 1b. Seed dos templates de workflow padrão (Sprint 14, Item 9).
            workflowTemplateSeeder.seedTemplates(companyId);

            // 1c. Lista inicial de procedimentos do segmento no catálogo.
            catalogTemplateSeeder.seedProcedures(companyId, segment);

            User creator = userRepository.findById(creatorUserId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Usuário criador não encontrado: " + creatorUserId));

            // 2. Membership OWNER (fonte de verdade). O trigger V033 eleva
            //    users.company_id quando for a primeira membership ativa.
            if (!membershipRepository.existsActiveByUserIdAndCompanyId(creator.getId(), companyId)) {
                membershipRepository.save(Membership.activate(creator.getId(), companyId, Membership.OWNER_ROLE));
            }

            // 3. RBAC: o criador recebe o papel CRM_ADMIN (administrador da empresa, V132).
            Role admin = roleRepository.findByNameAndCompanyId(RoleName.CRM_ADMIN.name(), companyId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Papel CRM_ADMIN não encontrado após o seed da nova empresa."));
            if (!userRoleRepository.existsByUserIdAndRoleId(creator.getId(), admin.getId())) {
                userRoleRepository.save(UserRole.assign(creator.getId(), admin.getId(), companyId));
            }

            // 3b. Agenda inicial (tipo "Avaliação" + horário do criador): sem ela o
            //     agente do WhatsApp não consegue marcar horários.
            schedulingTemplateSeeder.seedDefaults(companyId, creator.getId());

            // 4. Concede acesso ao CRM (idempotente) para o criador.
            creator.grantCrmAccess();
            userRepository.save(creator);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public CompanyResponse updateCompany(UUID id, UpdateCompanyRequest request,
                                         UUID requesterCompanyId, boolean isPlatformAdmin) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
        assertCompanyAccess(id, requesterCompanyId, isPlatformAdmin);

        String legalName = request.legalName() != null ? request.legalName() : company.getLegalName();
        String tradingName = request.tradingName() != null ? request.tradingName() : company.getTradingName();
        String email = request.email() != null ? request.email() : company.getEmail();
        String phone = request.phone() != null ? request.phone() : company.getPhone();
        String website = request.website() != null ? request.website() : company.getWebsite();
        String addressZipCode = request.addressZipCode() != null ? request.addressZipCode() : company.getAddressZipCode();
        String addressStreet = request.addressStreet() != null ? request.addressStreet() : company.getAddressStreet();
        String addressNumber = request.addressNumber() != null ? request.addressNumber() : company.getAddressNumber();
        String addressComplement = request.addressComplement() != null ? request.addressComplement() : company.getAddressComplement();
        String addressNeighborhood = request.addressNeighborhood() != null ? request.addressNeighborhood() : company.getAddressNeighborhood();
        String addressCity = request.addressCity() != null ? request.addressCity() : company.getAddressCity();
        String addressState = request.addressState() != null ? request.addressState() : company.getAddressState();
        String addressCountry = request.addressCountry() != null ? request.addressCountry() : company.getAddressCountry();
        // Plano, status e limites são comerciais (mudam cobrança e módulos): só o SUPER_ADMIN altera.
        CompanyPlan plan = isPlatformAdmin && request.plan() != null ? CompanyPlan.valueOf(request.plan().toUpperCase()) : company.getPlan();
        boolean planChanged = plan != company.getPlan();
        CompanyStatus status = isPlatformAdmin && request.status() != null ? CompanyStatus.valueOf(request.status().toUpperCase()) : company.getStatus();
        int maxUsers = isPlatformAdmin && request.maxUsers() != null ? request.maxUsers() : planChanged ? plan.defaultMaxUsers() : company.getMaxUsers();
        int maxStorageMb = isPlatformAdmin && request.maxStorageMb() != null ? request.maxStorageMb() : planChanged ? plan.defaultMaxStorageMb() : company.getMaxStorageMb();
        int maxContacts = isPlatformAdmin && request.maxContacts() != null ? request.maxContacts() : planChanged ? plan.defaultMaxContacts() : company.getMaxContacts();
        String logoUrl = request.logoUrl() != null ? validLogo(request.logoUrl()) : company.getLogoUrl();
        String notes = request.notes() != null ? request.notes() : company.getNotes();

        company.update(
                legalName, tradingName, email, phone, website,
                addressZipCode, addressStreet, addressNumber,
                addressComplement, addressNeighborhood,
                addressCity, addressState, addressCountry,
                plan, status, maxUsers, maxStorageMb, maxContacts,
                logoUrl, notes
        );
        if (request.cnpj() != null) {
            String document = request.cnpj().isBlank() ? null : request.cnpj().trim();
            if (document != null && !document.equals(company.getCnpj())) {
                companyRepository.findIdByCnpj(document)
                        .filter(otherId -> !otherId.equals(company.getId()))
                        .ifPresent(other -> {
                            throw new CompanyAlreadyExistsException("CNPJ", document);
                        });
            }
            company.changeDocument(document);
        }

        Company saved = companyRepository.save(company);
        if (planChanged) {
            applyPlanModules(saved.getId(), plan);
        }
        eventPublisher.publish(CompanyUpdatedEvent.create(saved));
        return mapToResponse(saved);
    }

    /** Troca de plano redefine os módulos para os do plano novo (mantém a especialidade). */
    private void applyPlanModules(UUID companyId, CompanyPlan plan) {
        CompanySegment segment = companyModulesRepository.findByCompanyId(companyId)
                .map(CompanyModules::segment)
                .orElse(CompanySegment.GENERIC);
        java.util.Set<CompanyModule> modules = java.util.EnumSet.copyOf(plan.defaultModules());
        if (segment != CompanySegment.TRICHOLOGY) {
            modules.remove(CompanyModule.TRICHOLOGY); // módulo exclusivo das clínicas de tricologia
        }
        companyModulesRepository.update(companyId, new CompanyModules(segment, modules));
    }

    @Override
    @Transactional
    public void deleteCompany(UUID id, UUID requesterCompanyId, boolean isPlatformAdmin) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
        // Salvaguarda: nunca permitir excluir a empresa em que o usuário está
        // logado (evita órfãos/bloqueio de acesso como os usuários de memberships
        // perdidos por CASCADE). Edição continua permitida via updateCompany.
        if (requesterCompanyId != null && requesterCompanyId.equals(id)) {
            throw new CompanyDeletionForbiddenException(id);
        }
        assertCompanyAccess(id, requesterCompanyId, isPlatformAdmin);
        // V219: encerra as contas que só existiam nesta empresa (e-mails liberados) e apaga a empresa.
        java.util.List<String> closedLogins = companyRepository.deleteWithAccounts(id);
        eventPublisher.publish(CompanyDeletedEvent.create(id, company.getLegalName(), company.getCnpj()));
        if (!closedLogins.isEmpty()) {
            eventPublisher.publish(new com.becommerce.crm.identity.domain.event.AccountsClosedEvent(closedLogins));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CompanySettingsResponse getCompanySettings(UUID companyId, UUID requesterCompanyId) {
        assertOwnCompanySettings(companyId, requesterCompanyId);
        return companySettingsRepository.findByCompanyId(companyId)
                .map(this::mapToSettingsResponse)
                .orElseGet(() -> new CompanySettingsResponse(
                        companyId.toString(),
                        CompanySettings.DEFAULT_TIMEZONE,
                        CompanySettings.DEFAULT_LOCALE,
                        CompanySettings.DEFAULT_CURRENCY,
                        null,
                        null,
                        false,
                        false,
                        null));
    }

    @Override
    @Transactional
    public CompanySettingsResponse updateCompanySettings(UUID companyId, UpdateCompanySettingsRequest request,
                                                         UUID requesterCompanyId) {
        assertOwnCompanySettings(companyId, requesterCompanyId);
        CompanySettings settings = companySettingsRepository.findByCompanyId(companyId)
                .orElseGet(() -> CompanySettings.create(
                        companyId,
                        CompanySettings.DEFAULT_TIMEZONE,
                        CompanySettings.DEFAULT_LOCALE,
                        CompanySettings.DEFAULT_CURRENCY,
                        null,
                        null));

        String timezone = request.timezone() != null ? request.timezone() : settings.getTimezone();
        String locale = request.locale() != null ? request.locale() : settings.getLocale();
        String currency = request.currency() != null ? request.currency() : settings.getCurrency();
        String businessHours = request.businessHours() != null ? request.businessHours() : settings.getBusinessHours();
        String notificationPreferences = request.notificationPreferences() != null
                ? request.notificationPreferences()
                : settings.getNotificationPreferences();

        settings.update(timezone, locale, currency, businessHours, notificationPreferences);
        if (request.requireContactCpf() != null) {
            settings.setRequireContactCpf(request.requireContactCpf());
        }
        if (request.autoBudgetFromProcedures() != null) {
            settings.setAutoBudgetFromProcedures(request.autoBudgetFromProcedures());
        }

        CompanySettings saved = companySettingsRepository.save(settings);
        return mapToSettingsResponse(saved);
    }

    private void assertCompanyAccess(UUID companyId, UUID requesterCompanyId, boolean isPlatformAdmin) {
        if (!isPlatformAdmin && !companyId.equals(requesterCompanyId)) {
            throw new CrmAccessDeniedException("Acesso a esta empresa não permitido.");
        }
    }

    private void assertOwnCompanySettings(UUID companyId, UUID requesterCompanyId) {
        if (!companyId.equals(requesterCompanyId)) {
            throw new CrmAccessDeniedException("Settings disponíveis apenas para a própria empresa.");
        }
    }

    private CompanyResponse mapToResponse(Company company) {
        CompanyResponse.AddressResponse address = new CompanyResponse.AddressResponse(
                company.getAddressZipCode(),
                company.getAddressStreet(),
                company.getAddressNumber(),
                company.getAddressComplement(),
                company.getAddressNeighborhood(),
                company.getAddressCity(),
                company.getAddressState(),
                company.getAddressCountry()
        );

        return new CompanyResponse(
                company.getId().toString(),
                company.getLegalName(),
                company.getTradingName(),
                company.getCnpj(),
                company.getStateRegistration(),
                company.getMunicipalRegistration(),
                company.getEmail(),
                company.getPhone(),
                company.getWebsite(),
                address,
                company.getStatus().name().toLowerCase(),
                company.getPlan().name().toLowerCase(),
                company.getMaxUsers(),
                company.getMaxStorageMb(),
                company.getMaxContacts(),
                company.getLogoUrl(),
                company.getNotes(),
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

    private CompanySummaryResponse mapToSummary(Company company) {
        return new CompanySummaryResponse(
                company.getId().toString(),
                company.getLegalName(),
                company.getTradingName(),
                company.getCnpj(),
                company.getEmail(),
                company.getPhone(),
                company.getStatus().name().toLowerCase(),
                company.getPlan().name().toLowerCase(),
                company.getMaxUsers(),
                company.getMaxContacts(),
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

    private CompanySettingsResponse mapToSettingsResponse(CompanySettings settings) {
        return new CompanySettingsResponse(
                settings.getCompanyId().toString(),
                settings.getTimezone(),
                settings.getLocale(),
                settings.getCurrency(),
                settings.getBusinessHours(),
                settings.getNotificationPreferences(),
                settings.isRequireContactCpf(),
                settings.isAutoBudgetFromProcedures(),
                settings.getUpdatedAt()
        );
    }

    /** Até ~2 MB de imagem embutida (data URL PNG/JPG/SVG) ou um link http(s); vazio remove. */
    private static final int MAX_LOGO_CHARS = 2_900_000;

    private static String validLogo(String logoUrl) {
        if (logoUrl.isBlank()) {
            return null;
        }
        boolean dataImage = logoUrl.startsWith("data:image/png;base64,")
                || logoUrl.startsWith("data:image/jpeg;base64,")
                || logoUrl.startsWith("data:image/svg+xml;base64,");
        boolean link = logoUrl.startsWith("https://") || logoUrl.startsWith("http://");
        if (!(dataImage || link) || logoUrl.length() > MAX_LOGO_CHARS) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Logo inválido: use PNG, JPG ou SVG de até 2 MB");
        }
        return logoUrl;
    }
}
