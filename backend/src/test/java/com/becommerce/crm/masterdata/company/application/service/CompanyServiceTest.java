package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.masterdata.company.application.dto.*;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import com.becommerce.crm.masterdata.company.application.port.output.CompanySettingsRepository;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.identity.application.port.output.RoleRepository;
import com.becommerce.crm.identity.application.port.output.UserRepository;
import com.becommerce.crm.identity.application.port.output.UserRoleRepository;
import com.becommerce.crm.identity.membership.application.port.output.MembershipRepository;
import com.becommerce.crm.masterdata.company.domain.*;
import com.becommerce.crm.masterdata.company.domain.event.CompanyCreatedEvent;
import com.becommerce.crm.masterdata.company.domain.event.CompanyDeletedEvent;
import com.becommerce.crm.masterdata.company.domain.event.CompanyUpdatedEvent;
import com.becommerce.crm.identity.domain.Role;
import com.becommerce.crm.identity.domain.User;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.identity.infrastructure.persistence.RoleSeedService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import com.becommerce.crm.identity.domain.event.AccountsClosedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanySettingsRepository companySettingsRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoleSeedService roleSeedService;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRoleRepository userRoleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyQuotaService quotaService;

    @Mock
    private com.becommerce.crm.automation.workflow.application.service.WorkflowTemplateSeeder workflowTemplateSeeder;

    @Mock
    private com.becommerce.crm.masterdata.company.application.port.output.CompanyModulesRepository companyModulesRepository;

    @Mock
    private com.becommerce.crm.masterdata.catalog.application.service.CatalogTemplateSeeder catalogTemplateSeeder;

    @Mock
    private com.becommerce.crm.sales.scheduling.application.service.SchedulingTemplateSeeder schedulingTemplateSeeder;

    @Mock
    private TenantContext tenantContext;

    @InjectMocks
    private CompanyService companyService;

    private Company sampleCompany;
    private User sampleUser;
    private Role sampleAdminRole;

    @BeforeEach
    void setUp() {
        sampleCompany = Company.create(
                "Empresa LTDA", "Empresa", "12345678000190",
                "123456789", "987654321",
                "contato@empresa.com", "(11) 99999-0000", "https://empresa.com",
                "01001000", "Rua Teste", "100", "Sala 1",
                "Centro", "São Paulo", "SP", "Brasil",
                CompanyPlan.STARTER, 5, 1024, 500, null, null
        );
        sampleUser = mock(User.class);
        lenient().when(sampleUser.getId()).thenReturn(UUID.randomUUID());
        sampleAdminRole = mock(Role.class);
        lenient().when(sampleAdminRole.getId()).thenReturn(UUID.randomUUID());
        lenient().when(userRepository.findById(any(UUID.class))).thenReturn(Optional.of(sampleUser));
        lenient().when(roleRepository.findByNameAndCompanyId(anyString(), any(UUID.class)))
                .thenReturn(Optional.of(sampleAdminRole));
        lenient().when(userRoleRepository.existsByUserIdAndRoleId(any(UUID.class), any(UUID.class)))
                .thenReturn(false);
        lenient().when(companyModulesRepository.update(any(UUID.class), any())).thenReturn(true);
    }

    @Test
    void shouldGetOwnCompany() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));

        CompanyResponse response = companyService.getCompanyById(
                sampleCompany.getId(), sampleCompany.getId(), false);

        assertEquals(sampleCompany.getId().toString(), response.id());
        assertEquals("Empresa LTDA", response.legalName());
        assertEquals("12345678000190", response.cnpj());
        assertEquals("active", response.status());
        assertEquals("starter", response.plan());
        assertEquals(500, response.maxContacts());
    }

    @Test
    void shouldGetAnyCompanyAsSuperAdmin() {
        UUID otherCompanyId = UUID.randomUUID();
        when(companyRepository.findById(otherCompanyId)).thenReturn(Optional.of(sampleCompany));

        CompanyResponse response = companyService.getCompanyById(otherCompanyId, sampleCompany.getId(), true);

        assertNotNull(response);
        verify(companyRepository).findById(otherCompanyId);
    }

    @Test
    void shouldThrowWhenAccessingOtherCompanyAsMember() {
        UUID otherCompanyId = UUID.randomUUID();
        when(companyRepository.findById(otherCompanyId)).thenReturn(Optional.of(sampleCompany));

        assertThrows(CrmAccessDeniedException.class,
                () -> companyService.getCompanyById(otherCompanyId, sampleCompany.getId(), false));
    }

    @Test
    void shouldThrowWhenCompanyNotFound() {
        UUID id = UUID.randomUUID();
        when(companyRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(CompanyNotFoundException.class,
                () -> companyService.getCompanyById(id, id, true));
    }

    @Test
    void shouldListAllCompaniesForSuperAdmin() {
        Company another = Company.create(
                "Outra LTDA", "Outra", "99999999000199",
                null, null,
                "contato@outra.com", "(11) 88888-0000", null,
                "02002000", "Rua Outra", "200", null,
                "Bairro", "Rio de Janeiro", "RJ", "Brasil",
                CompanyPlan.PROFESSIONAL, 10, 2048, 1000, null, null
        );

        when(companyRepository.findAll()).thenReturn(List.of(sampleCompany, another));

        List<CompanySummaryResponse> result = companyService.listCompanies(sampleCompany.getId(), true);

        assertEquals(2, result.size());
        assertEquals("Empresa LTDA", result.get(0).legalName());
        assertEquals("Outra LTDA", result.get(1).legalName());
    }

    @Test
    void shouldListOnlyOwnCompanyForMember() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));

        List<CompanySummaryResponse> result = companyService.listCompanies(sampleCompany.getId(), false);

        assertEquals(1, result.size());
        assertEquals("Empresa LTDA", result.get(0).legalName());
        verify(companyRepository, never()).findAll();
    }

    @Test
    void shouldCreateCompanyWithDefaultMaxContacts() {
        when(companyRepository.existsByCnpj("12345678000190")).thenReturn(false);
        when(companyRepository.existsByEmail("contato@empresa.com")).thenReturn(false);
        when(companyRepository.save(any(Company.class))).thenReturn(sampleCompany);
        when(membershipRepository.existsActiveByUserIdAndCompanyId(any(UUID.class), any(UUID.class)))
                .thenReturn(false);

        CreateCompanyRequest request = new CreateCompanyRequest(
                "Empresa LTDA", "Empresa", "12345678000190",
                "123456789", "987654321",
                "contato@empresa.com", "(11) 99999-0000", "https://empresa.com",
                "01001000", "Rua Teste", "100", "Sala 1",
                "Centro", "São Paulo", "SP", "Brasil",
                "STARTER", 5, 1024, null, null, null, null, null
        );

        CompanyResponse response = companyService.createCompany(request, sampleUser.getId());

        assertNotNull(response.id());
        assertEquals("Empresa LTDA", response.legalName());

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).save(captor.capture());
        assertEquals(CompanyPlan.STARTER, captor.getValue().getPlan());
        assertEquals(CompanyStatus.ACTIVE, captor.getValue().getStatus());
        assertEquals(2000, captor.getValue().getMaxContacts());

        verify(roleSeedService).seedRoles(any(UUID.class));
        verify(membershipRepository).save(any());
        verify(userRoleRepository).save(any());
        verify(eventPublisher).publish(any(CompanyCreatedEvent.class));
    }

    @Test
    void shouldThrowWhenCnpjAlreadyExists() {
        when(companyRepository.existsByCnpj("12345678000190")).thenReturn(true);

        CreateCompanyRequest request = new CreateCompanyRequest(
                "Empresa LTDA", "Empresa", "12345678000190",
                null, null,
                "contato@empresa.com", "(11) 99999-0000", null,
                "01001000", "Rua Teste", "100", null,
                "Centro", "São Paulo", "SP", "Brasil",
                "STARTER", null, null, null, null, null, null, null
        );

        assertThrows(CompanyAlreadyExistsException.class, () -> companyService.createCompany(request, sampleUser.getId()));
        verify(companyRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenEmailAlreadyExists() {
        when(companyRepository.existsByCnpj("12345678000190")).thenReturn(false);
        when(companyRepository.existsByEmail("contato@empresa.com")).thenReturn(true);

        CreateCompanyRequest request = new CreateCompanyRequest(
                "Empresa LTDA", "Empresa", "12345678000190",
                null, null,
                "contato@empresa.com", "(11) 99999-0000", null,
                "01001000", "Rua Teste", "100", null,
                "Centro", "São Paulo", "SP", "Brasil",
                "STARTER", null, null, null, null, null, null, null
        );

        assertThrows(CompanyAlreadyExistsException.class, () -> companyService.createCompany(request, sampleUser.getId()));
    }

    @Test
    void shouldUpdateOwnCompany() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenReturn(sampleCompany);

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                "Updated LTDA", null, null, null, null,
                null, null, null, null, null, null, null, null,
                "PROFESSIONAL", null, 10, null, 1000, null, null, null
        );

        CompanyResponse response = companyService.updateCompany(
                sampleCompany.getId(), request, sampleCompany.getId(), false);

        assertEquals("Updated LTDA", response.legalName());
        verify(eventPublisher).publish(any(CompanyUpdatedEvent.class));
    }

    @Test
    void shouldApplyPlanLimitsWhenPlanChangesWithoutExplicitLimits() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                "ENTERPRISE", null, null, 600000, null, null, null, null
        );

        companyService.updateCompany(sampleCompany.getId(), request, sampleCompany.getId(), true);

        assertEquals(50, sampleCompany.getMaxUsers());
        assertEquals(600000, sampleCompany.getMaxStorageMb());
        assertEquals(200000, sampleCompany.getMaxContacts());
    }

    @Test
    void planChangeAppliesPlanModulesKeepingSegment() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(companyModulesRepository.findByCompanyId(sampleCompany.getId())).thenReturn(Optional.of(
                new CompanyModules(CompanySegment.DENTAL, java.util.EnumSet.allOf(CompanyModule.class))));
        CompanyPlan newPlan = sampleCompany.getPlan() == CompanyPlan.ESSENTIAL
                ? CompanyPlan.STARTER : CompanyPlan.ESSENTIAL;

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                newPlan.name(), null, null, null, null, null, null, null
        );

        companyService.updateCompany(sampleCompany.getId(), request, null, true);

        org.mockito.ArgumentCaptor<CompanyModules> captor = org.mockito.ArgumentCaptor.forClass(CompanyModules.class);
        verify(companyModulesRepository).update(eq(sampleCompany.getId()), captor.capture());
        assertEquals(CompanySegment.DENTAL, captor.getValue().segment());
        java.util.Set<CompanyModule> expected = java.util.EnumSet.copyOf(newPlan.defaultModules());
        expected.remove(CompanyModule.TRICHOLOGY); // só clínicas de tricologia recebem o módulo
        assertEquals(expected, captor.getValue().enabledModules());
    }

    @Test
    void samePlanDoesNotTouchModules() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                "Novo Nome", null, null, null, null,
                null, null, null, null, null, null, null, null,
                sampleCompany.getPlan().name(), null, null, null, null, null, null, null
        );

        companyService.updateCompany(sampleCompany.getId(), request, null, true);

        verify(companyModulesRepository, never()).update(any(), any());
    }

    @Test
    void companyAdminCannotChangePlanStatusOrLimits() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        CompanyPlan plan = sampleCompany.getPlan();
        CompanyStatus status = sampleCompany.getStatus();
        int maxUsers = sampleCompany.getMaxUsers();
        CompanyPlan other = plan == CompanyPlan.ENTERPRISE ? CompanyPlan.ESSENTIAL : CompanyPlan.ENTERPRISE;

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                "Nome da Clínica", null, null, null, null,
                null, null, null, null, null, null, null, null,
                other.name(), "SUSPENDED", 999, 999999, 999999, null, null, null
        );

        companyService.updateCompany(sampleCompany.getId(), request, sampleCompany.getId(), false);

        assertEquals("Nome da Clínica", sampleCompany.getLegalName());
        assertEquals(plan, sampleCompany.getPlan());
        assertEquals(status, sampleCompany.getStatus());
        assertEquals(maxUsers, sampleCompany.getMaxUsers());
        verify(companyModulesRepository, never()).update(any(), any());
    }

    @Test
    void shouldKeepNegotiatedLimitsWhenPlanDoesNotChange() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        int maxUsers = sampleCompany.getMaxUsers();

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                "Novo Nome", null, null, null, null,
                null, null, null, null, null, null, null, null,
                sampleCompany.getPlan().name(), null, null, null, null, null, null, null
        );

        companyService.updateCompany(sampleCompany.getId(), request, sampleCompany.getId(), false);

        assertEquals(maxUsers, sampleCompany.getMaxUsers());
    }

    @Test
    void shouldClearDocumentWhenUpdatedBlank() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, "  "
        );

        companyService.updateCompany(sampleCompany.getId(), request, sampleCompany.getId(), false);

        assertNull(sampleCompany.getCnpj());
    }

    @Test
    void shouldRejectDocumentUsedByAnotherCompany() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.findIdByCnpj("123.456.789-09")).thenReturn(Optional.of(UUID.randomUUID()));

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, "123.456.789-09"
        );

        assertThrows(CompanyAlreadyExistsException.class,
                () -> companyService.updateCompany(sampleCompany.getId(), request, sampleCompany.getId(), false));
    }

    @Test
    void shouldThrowWhenUpdatingOtherCompanyAsMember() {
        UUID otherCompanyId = UUID.randomUUID();
        when(companyRepository.findById(otherCompanyId)).thenReturn(Optional.of(sampleCompany));

        UpdateCompanyRequest request = new UpdateCompanyRequest(
                "Updated LTDA", null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null
        );

        assertThrows(CrmAccessDeniedException.class,
                () -> companyService.updateCompany(otherCompanyId, request, sampleCompany.getId(), false));
    }

    @Test
    void shouldPreventDeletingOwnCompany() {
        when(companyRepository.findById(sampleCompany.getId())).thenReturn(Optional.of(sampleCompany));

        assertThrows(CompanyDeletionForbiddenException.class,
                () -> companyService.deleteCompany(sampleCompany.getId(), sampleCompany.getId(), true));
        verify(companyRepository, never()).deleteWithAccounts(any());
        verify(eventPublisher, never()).publish(any(CompanyDeletedEvent.class));
    }

    @Test
    void shouldAllowSuperAdminDeletingOtherCompany() {
        UUID otherCompanyId = UUID.randomUUID();
        when(companyRepository.findById(otherCompanyId)).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.deleteWithAccounts(otherCompanyId)).thenReturn(List.of());

        companyService.deleteCompany(otherCompanyId, sampleCompany.getId(), true);

        verify(companyRepository).deleteWithAccounts(otherCompanyId);
        verify(eventPublisher).publish(any(CompanyDeletedEvent.class));
        verify(eventPublisher, never()).publish(any(AccountsClosedEvent.class));
    }

    @Test
    void deletingCompanyAsksToRemoveTheLoginsOfAccountsThatOnlyExistedThere() {
        UUID otherCompanyId = UUID.randomUUID();
        when(companyRepository.findById(otherCompanyId)).thenReturn(Optional.of(sampleCompany));
        when(companyRepository.deleteWithAccounts(otherCompanyId)).thenReturn(List.of("kc-1", "kc-2"));

        companyService.deleteCompany(otherCompanyId, sampleCompany.getId(), true);

        verify(eventPublisher).publish(new AccountsClosedEvent(List.of("kc-1", "kc-2")));
    }

    @Test
    void shouldThrowWhenDeletingNonexistentCompany() {
        UUID id = UUID.randomUUID();
        when(companyRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(CompanyNotFoundException.class,
                () -> companyService.deleteCompany(id, id, true));
        verify(companyRepository, never()).deleteWithAccounts(any());
    }

    @Test
    void shouldGetSettingsWithDefaultsWhenAbsent() {
        UUID companyId = UUID.randomUUID();
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());

        CompanySettingsResponse response = companyService.getCompanySettings(companyId, companyId);

        assertEquals(companyId.toString(), response.companyId());
        assertEquals("America/Sao_Paulo", response.timezone());
        assertEquals("pt-BR", response.locale());
        assertEquals("BRL", response.currency());
    }

    @Test
    void shouldGetPersistedSettings() {
        UUID companyId = UUID.randomUUID();
        CompanySettings settings = CompanySettings.create(
                companyId, "America/New_York", "en-US", "USD", "{\"seg\":\"09-18\"}", "{\"email\":true}");
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(settings));

        CompanySettingsResponse response = companyService.getCompanySettings(companyId, companyId);

        assertEquals("America/New_York", response.timezone());
        assertEquals("en-US", response.locale());
        assertEquals("USD", response.currency());
        assertEquals("{\"seg\":\"09-18\"}", response.businessHours());
    }

    @Test
    void shouldThrowWhenGettingSettingsOfOtherCompany() {
        UUID otherCompanyId = UUID.randomUUID();
        UUID requesterCompanyId = UUID.randomUUID();

        assertThrows(CrmAccessDeniedException.class,
                () -> companyService.getCompanySettings(otherCompanyId, requesterCompanyId));
    }

    @Test
    void shouldUpdateSettingsCreatingWhenAbsent() {
        UUID companyId = UUID.randomUUID();
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());
        when(companySettingsRepository.save(any(CompanySettings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpdateCompanySettingsRequest request = new UpdateCompanySettingsRequest(
                "America/Sao_Paulo", "pt-BR", "BRL", "{\"seg\":\"09-18\"}", null, null, null);

        CompanySettingsResponse response = companyService.updateCompanySettings(companyId, request, companyId);

        assertEquals("America/Sao_Paulo", response.timezone());
        assertEquals("{\"seg\":\"09-18\"}", response.businessHours());
        ArgumentCaptor<CompanySettings> captor = ArgumentCaptor.forClass(CompanySettings.class);
        verify(companySettingsRepository).save(captor.capture());
        assertEquals(companyId, captor.getValue().getCompanyId());
    }

    @Test
    void shouldUpdateExistingSettingsPartially() {
        UUID companyId = UUID.randomUUID();
        CompanySettings existing = CompanySettings.create(
                companyId, "America/Sao_Paulo", "pt-BR", "BRL", "{\"seg\":\"09-18\"}", null);
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));
        when(companySettingsRepository.save(any(CompanySettings.class))).thenReturn(existing);

        UpdateCompanySettingsRequest request = new UpdateCompanySettingsRequest("Europe/Lisbon", null, null, null, null, null, null);

        CompanySettingsResponse response = companyService.updateCompanySettings(companyId, request, companyId);

        assertEquals("Europe/Lisbon", response.timezone());
        assertEquals("pt-BR", response.locale());
        assertEquals("BRL", response.currency());
    }
}
