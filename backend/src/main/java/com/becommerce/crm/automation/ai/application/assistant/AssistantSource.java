package com.becommerce.crm.automation.ai.application.assistant;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Contagens que o assistente sabe explicar em "Como contamos"; a tela tem o texto de cada uma. */
public enum AssistantSource {
    TASK_COUNT,
    TASK_LIST,
    WAITING,
    STALE_DEALS;

    private static final Map<String, AssistantSource> BY_TOOL = Map.of(
            "summarize_team_tasks", TASK_COUNT,
            "list_open_tasks", TASK_LIST,
            "list_waiting_customers", WAITING,
            "list_stale_deals", STALE_DEALS);

    /** Contagens usadas na resposta, sem repetir; nulo quando nenhuma. */
    public static String fromTools(Collection<String> tools) {
        String joined = tools.stream().map(BY_TOOL::get).filter(Objects::nonNull).distinct().sorted()
                .map(Enum::name).collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }
}
