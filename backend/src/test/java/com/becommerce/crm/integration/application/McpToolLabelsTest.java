package com.becommerce.crm.integration.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.becommerce.crm.automation.ai.application.tool.AbstractAiReadTool;
import com.becommerce.crm.automation.ai.application.tool.AiTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolRegistry;
import com.becommerce.crm.integration.infrastructure.PlatformRepository;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.McpSettings;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

class McpToolLabelsTest {

    @Test
    void todaFerramentaDeLeituraTemNomeAmigavel() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(AbstractAiReadTool.class));
        List<String> names = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents("com.becommerce.crm.automation.ai")) {
            Field name = Class.forName(bean.getBeanClassName()).getDeclaredField("NAME");
            name.setAccessible(true);
            names.add((String) name.get(null));
        }
        assertThat(names).isNotEmpty();
        assertThat(McpToolLabels.ALL).extracting(McpToolLabels.Label::name).containsExactlyInAnyOrderElementsOf(names);
    }

    @Test
    void assistenteRecebeTituloEIdentificadorContinuaIgual() {
        AiTool tool = mock(AiTool.class);
        when(tool.name()).thenReturn("search_contacts");
        when(tool.description()).thenReturn("Busca contatos");
        when(tool.risk()).thenReturn("READ");
        when(tool.requiredPermission()).thenReturn("contact:read");
        PlatformRepository repository = mock(PlatformRepository.class);
        when(repository.mcp(any())).thenReturn(new McpSettings(true, List.of("search_contacts")));
        CurrentUser user = mock(CurrentUser.class);
        when(user.companyId()).thenReturn(UUID.randomUUID());
        when(user.permissions()).thenReturn(List.of("contact:read"));

        McpService service = new McpService(repository, new AiToolRegistry(List.of(tool)), new ObjectMapper());

        assertThat(service.listTools(user)).singleElement().satisfies(t -> assertThat(t)
                .containsEntry("name", "search_contacts")
                .containsEntry("title", "Buscar contatos")
                .containsEntry("annotations", Map.of("title", "Buscar contatos", "readOnlyHint", true)));
    }
}
