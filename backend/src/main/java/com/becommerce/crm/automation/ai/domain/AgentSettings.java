package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Configuração completa de um agente (V203): status, modelo, estilo, memória,
 * comportamento, horário, limites, ligações, intenções e apps conectados.
 * Complementa {@link AgentProfile} (identidade e regras) e mora nas mesmas
 * linhas de {@code agent_profiles}.
 */
public record AgentSettings(
        String status,
        String avatarUrl,
        String modelName,
        BigDecimal temperature,
        String greetingMessage,
        String toneOfVoice,
        String responseLength,
        String languageMode,
        int memoryWindow,
        BehaviorFlags behaviorFlags,
        String businessHoursMode,
        String outOfHoursAction,
        Integer typingWaitSeconds,
        List<String> forbiddenTopics,
        Integer maxFallbackAttempts,
        Instant lastTestedAt,
        boolean shadowModeEnabled,
        String voiceName,
        boolean answerCalls,
        String callVoice,
        String callPace,
        List<AgentIntent> intents,
        List<String> connectedAppCategories) {

    public static final String LIGADO = "LIGADO";
    public static final String SO_EM_FLUXOS = "SO_EM_FLUXOS";
    public static final String PAUSADO = "PAUSADO";
    public static final String RASCUNHO = "RASCUNHO";

    public static final Set<String> STATUSES = Set.of(LIGADO, SO_EM_FLUXOS, PAUSADO, RASCUNHO);
    /** Modelos suportados, do mais barato ao mais capaz (ordem da tela). */
    public static final List<String> MODEL_OPTIONS = List.of("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o", "gpt-4.1");
    public static final Set<String> MODELS = Set.copyOf(MODEL_OPTIONS);
    public static final Set<String> TONES = Set.of("AMIGAVEL", "FORMAL", "DIVERTIDO", "OBJETIVO");
    public static final Set<String> LENGTHS = Set.of("CURTAS", "EQUILIBRADAS", "DETALHADAS");
    public static final Set<String> LANGUAGES = Set.of("SEGUIR_CANAL", "DETECTAR_AUTO");
    public static final Set<Integer> MEMORY_WINDOWS = Set.of(10, 20, 40);
    public static final Set<String> HOURS_MODES = Set.of("QUALQUER_HORA", "HORARIO_COMERCIAL_CONTA");
    public static final Set<String> OUT_OF_HOURS = Set.of("AVISAR", "TRANSFERIR", "IGNORAR");
    public static final int MAX_FORBIDDEN_TOPICS = 20;

    /** Status que fazem o agente responder (sincronizados com {@code is_active}). */
    public static boolean isActiveStatus(String status) {
        return LIGADO.equals(status) || SO_EM_FLUXOS.equals(status);
    }

    public AgentSettings {
        forbiddenTopics = forbiddenTopics == null ? List.of() : List.copyOf(forbiddenTopics);
        intents = intents == null ? List.of() : List.copyOf(intents);
        connectedAppCategories = connectedAppCategories == null ? List.of() : List.copyOf(connectedAppCategories);
        behaviorFlags = behaviorFlags == null ? BehaviorFlags.DEFAULT : behaviorFlags;
    }

    /** Padrões da V203 para um agente novo. */
    public static AgentSettings defaults(String status) {
        return new AgentSettings(status, null, "gpt-4o-mini", new BigDecimal("0.50"), null, "AMIGAVEL",
                "EQUILIBRADAS", "SEGUIR_CANAL", 20, BehaviorFlags.DEFAULT, "QUALQUER_HORA", "AVISAR", null,
                List.of(), null, null, false, "coral", false, "marin", "normal", List.of(), List.of());
    }

    public AgentSettings withStatus(String newStatus) {
        return new AgentSettings(newStatus, avatarUrl, modelName, temperature, greetingMessage, toneOfVoice,
                responseLength, languageMode, memoryWindow, behaviorFlags, businessHoursMode, outOfHoursAction,
                typingWaitSeconds, forbiddenTopics, maxFallbackAttempts, lastTestedAt, shadowModeEnabled,
                voiceName, answerCalls, callVoice, callPace, intents, connectedAppCategories);
    }

    /** Liga/desliga de comportamento (coluna {@code behavior_flags}). */
    public record BehaviorFlags(boolean useEmojis, boolean handoffOnUnknown, boolean canSchedule,
                                boolean debounceMessages, boolean understandAudio, boolean replyWithAudio) {

        public static final BehaviorFlags DEFAULT = new BehaviorFlags(false, true, false, true, true, false);
    }

    /** Intenção: o que o cliente quer e como o agente deve agir. */
    public record AgentIntent(String name, String description, List<String> examples, String action) {

        public AgentIntent {
            examples = examples == null ? List.of() : List.copyOf(examples);
        }
    }
}
