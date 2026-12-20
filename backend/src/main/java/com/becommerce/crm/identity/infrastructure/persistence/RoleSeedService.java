package com.becommerce.crm.identity.infrastructure.persistence;

import com.becommerce.crm.identity.application.port.output.PermissionRepository;
import com.becommerce.crm.identity.application.port.output.RolePermissionRepository;
import com.becommerce.crm.identity.application.port.output.RoleRepository;
import com.becommerce.crm.identity.domain.Permission;
import com.becommerce.crm.identity.domain.Role;
import com.becommerce.crm.identity.domain.RolePermission;
import com.becommerce.crm.identity.domain.valueobject.RoleName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Seed de papéis (RBAC) de um tenant, reutilizado em tempo de startup
 * (RoleDataSeeder) e no onboarding (8.3, criação de empresa self-service).
 *
 * <p>Must run com {@code TenantContext} já definido para a empresa-alvo: as
 * policies RLS (V019) exigem {@code company_id = app.current_tenant_id()}
 * para INSERT em {@code roles} e {@code role_permissions}.
 */
@Service
public class RoleSeedService {

    private static final Logger log = LoggerFactory.getLogger(RoleSeedService.class);

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    public RoleSeedService(RoleRepository roleRepository,
                           PermissionRepository permissionRepository,
                           RolePermissionRepository rolePermissionRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
    }

    /**
     * Acesso às páginas do menu (V066). A V066 só concedeu essas permissões às
     * empresas que já existiam; sem elas aqui, empresas criadas depois ficavam
     * sem Pipeline, Leads, Inbox etc. mesmo com as demais permissões ativas.
     */
    private static final List<String> MENU_PAGE_VIEWS = List.of(
        "dashboard:page:view", "lead:page:view", "pipeline:page:view",
        "task:page:view", "activity:page:view", "workflow:page:view",
        "notification:page:view", "campaign:page:view", "omnichannel:page:view",
        "team-chat:use"
    );

    private static List<String> withPageViews(List<String> permissions, String... extraPageViews) {
        List<String> all = new ArrayList<>(permissions);
        all.addAll(MENU_PAGE_VIEWS);
        all.addAll(List.of(extraPageViews));
        return all;
    }

    public void seedRoles(UUID companyId) {
        Map<RoleName, List<String>> rolePermissions = new EnumMap<>(RoleName.class);
        rolePermissions.put(RoleName.CRM_ADMIN, List.of("*"));
        rolePermissions.put(RoleName.ADMIN, withPageViews(List.of(
            "user:create", "user:read", "user:update", "user:delete", "user:invite",
            "role:create", "role:read", "role:update", "role:delete", "role:assign",
            "role:manage", "permission:assign",
            "company:view", "company:create", "company:update",
            "dashboard:view",
            "lead:create", "lead:read", "lead:update", "lead:delete",
            "contact:create", "contact:read", "contact:update", "contact:delete",
            "pipeline:view", "pipeline:update",
            "opportunity:create", "opportunity:read", "opportunity:update", "opportunity:delete",
            "opportunity:move", "opportunity:win", "opportunity:lose",
            "chat:view", "chat:send",
            "campaign:create", "campaign:read", "campaign:update", "campaign:delete",
            "publication:read", "publication:create", "publication:update", "publication:delete",
            "publication:publish",
            "report:view", "report:export",
            "settings:view", "settings:update",
            "audit:read", "audit:export",
            "membership:view", "membership:manage",
            "activity:create", "activity:read", "activity:update", "activity:delete",
            "task:create", "task:read", "task:update", "task:delete",
            "appointment:create", "appointment:read", "appointment:update", "appointment:delete",
            "scheduling:configure", "appointment:page:view",
            "workflow:create", "workflow:read", "workflow:update", "workflow:delete",
            "notification:create", "notification:read", "notification:update", "notification:delete",
            "ai:suggest",
            "ai:chat",
            "catalog:read", "catalog:manage",
            "anamnesis:read", "anamnesis:manage",
            "finance:read", "finance:manage",
            "inventory:read", "inventory:manage",
            "person:read", "person:create", "person:update", "person:delete", "person:sensitive",
            "person:bank", "person:merge", "supplier:manage", "employee:manage", "employee:salary",
            "location:manage",
            "trichology:read", "trichology:write", "trichology:approve", "trichology:settings",
            "ai:agent-config",
            "dashboard:operational",
            "omnichannel:read", "omnichannel:create", "omnichannel:update",
            "omnichannel:delete", "omnichannel:send", "omnichannel:takeover", "omnichannel:monitor",
            "omnichannel:followup", "omnichannel:followup:read",
            "contact:page:view", "contact:field:email:update", "contact:field:phone:update",
            "security:page:view", "team-chat:delete"
        ), "audit:page:view"));
        rolePermissions.put(RoleName.MANAGER, withPageViews(List.of(
            "user:read", "user:update",
            "role:read",
            "dashboard:view",
            "lead:create", "lead:read", "lead:update", "lead:delete",
            "contact:create", "contact:read", "contact:update", "contact:delete",
            "pipeline:view", "pipeline:update",
            "opportunity:create", "opportunity:read", "opportunity:update", "opportunity:delete",
            "opportunity:move", "opportunity:win", "opportunity:lose",
            "chat:view", "chat:send",
            "campaign:create", "campaign:read", "campaign:update", "campaign:delete",
            "publication:read", "publication:create", "publication:update", "publication:publish",
            "report:view", "report:export",
            "settings:view",
            "audit:read",
            "activity:create", "activity:read", "activity:update", "activity:delete",
            "task:create", "task:read", "task:update", "task:delete",
            "appointment:create", "appointment:read", "appointment:update", "appointment:delete",
            "scheduling:configure", "appointment:page:view",
            "workflow:create", "workflow:read", "workflow:update", "workflow:delete",
            "notification:create", "notification:read", "notification:update",
            "ai:suggest",
            "ai:chat",
            "catalog:read", "catalog:manage",
            "anamnesis:read", "anamnesis:manage",
            "finance:read", "finance:manage",
            "inventory:read", "inventory:manage",
            "person:read", "person:create", "person:update", "person:delete", "person:sensitive",
            "person:merge", "supplier:manage", "employee:manage", "location:manage",
            "trichology:read", "trichology:write", "trichology:approve",
            "dashboard:operational",
            "omnichannel:read", "omnichannel:update", "omnichannel:send", "omnichannel:takeover",
            "omnichannel:monitor",
            "omnichannel:followup", "omnichannel:followup:read",
            "contact:page:view", "contact:field:email:update", "contact:field:phone:update"
        ), "audit:page:view"));
        rolePermissions.put(RoleName.AGENT, withPageViews(List.of(
            "dashboard:view",
            "lead:create", "lead:read", "lead:update",
            "contact:create", "contact:read", "contact:update",
            "pipeline:view",
            "opportunity:create", "opportunity:read", "opportunity:update", "opportunity:move",
            "chat:view", "chat:send",
            "campaign:read",
            "publication:read", "publication:create", "publication:update",
            "report:view",
            "activity:create", "activity:read", "activity:update",
            "task:create", "task:read", "task:update",
            "appointment:create", "appointment:read", "appointment:update", "appointment:page:view",
            "workflow:read",
            "notification:create", "notification:read", "notification:update",
            "ai:suggest",
            "ai:chat",
            "catalog:read",
            "anamnesis:read",
            "inventory:read",
            "person:read", "person:create", "person:update", "person:sensitive",
            "trichology:read", "trichology:write",
            "dashboard:operational",
            "omnichannel:read", "omnichannel:send", "omnichannel:takeover",
            "omnichannel:followup", "omnichannel:followup:read",
            "contact:page:view", "contact:field:email:update", "contact:field:phone:update"
        )));
        rolePermissions.put(RoleName.VIEWER, withPageViews(List.of(
            "dashboard:view",
            "lead:read",
            "contact:read",
            "pipeline:view",
            "opportunity:read",
            "chat:view",
            "campaign:read",
            "publication:read",
            "report:view",
            "activity:read",
            "task:read",
            "appointment:read", "appointment:page:view",
            "workflow:read",
            "notification:read",
            "ai:chat",
            "catalog:read",
            "anamnesis:read",
            "inventory:read",
            "person:read",
            "trichology:read",
            "dashboard:operational",
            "omnichannel:read",
            "omnichannel:followup:read",
            "contact:page:view"
        )));

        for (Map.Entry<RoleName, List<String>> entry : rolePermissions.entrySet()) {
            RoleName roleName = entry.getKey();
            List<String> permNames = entry.getValue();

            Role role = roleRepository.findByNameAndCompanyId(roleName.name(), companyId).orElseGet(() -> {
                Role newRole = Role.createSystem(roleName.name(), companyId);
                newRole.setDescription(roleName.getDisplayName());
                newRole.setSystem(true);
                return roleRepository.save(newRole);
            });

            if (permNames.contains("*")) {
                for (Permission permission : permissionRepository.findAll()) {
                    if (!rolePermissionRepository.existsByRoleIdAndPermissionId(role.getId(), permission.getId())) {
                        rolePermissionRepository.save(RolePermission.create(role.getId(), permission.getId()));
                    }
                }
                continue;
            }

            for (String permName : permNames) {
                permissionRepository.findByName(permName).ifPresent(permission -> {
                    if (!rolePermissionRepository.existsByRoleIdAndPermissionId(role.getId(), permission.getId())) {
                        rolePermissionRepository.save(RolePermission.create(role.getId(), permission.getId()));
                    }
                });
            }
        }

        log.info("Role seeding completed (company={})", companyId);
    }
}
