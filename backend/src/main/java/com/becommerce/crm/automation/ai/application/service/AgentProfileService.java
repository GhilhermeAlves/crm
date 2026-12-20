package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentProfileRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentProfileResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentsOverview;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.ChannelView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.Readiness;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ReadinessItem;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SenderAgent;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SenderAgentFile;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.VersionView;
import com.becommerce.crm.automation.ai.application.guardrail.AgentAppCategories;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository.ChannelLink;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.AgentTemplate;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AgentSettings.BehaviorFlags;
import com.becommerce.crm.automation.ai.domain.AiAgentNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiAgentNotReadyException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Agentes de IA da empresa (Fases 3 e 3.1): CRUD com a configuração completa,
 * histórico de versões a cada salvamento, status com checagem de prontidão,
 * duplicação, IAs prontas e exportação/importação no formato {@code sender.agent} v1.
 * O agente padrão não pode ser excluído nem sair de LIGADO: ele atende todo número sem vínculo.
 */
@Service
public class AgentProfileService {

    public static final String EXPORT_FORMAT = "sender.agent";
    static final int EXPORT_VERSION = 1;
    static final int KPI_DAYS = 30;

    private final AgentProfileRepository profiles;
    private AgentSettingsRepository settings;
    private AgentLabRepository lab;
    private KnowledgeRepository knowledge;
    private AgentConfigRepository agentConfigs;
    private ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private com.becommerce.crm.masterdata.catalog.application.service.CatalogService catalog;

    private com.becommerce.crm.masterdata.company.mail.CompanyMailService mail;

    /** E-mail da empresa: a prontidão do agente de e-mail depende dele, não de um número de WhatsApp. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setMail(com.becommerce.crm.masterdata.company.mail.CompanyMailService mail) {
        this.mail = mail;
    }

    /** Catálogo da empresa: para quem vende, ele já é a base de conhecimento dos produtos. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCatalog(com.becommerce.crm.masterdata.catalog.application.service.CatalogService catalog) {
        this.catalog = catalog;
    }

    /** Agente com Vendas/ERP e catálogo com item ativo: o catálogo responde preço e produto. */
    private boolean catalogAnswers(UUID companyId, AgentSettings s) {
        if (catalog == null || s.connectedAppCategories().stream().noneMatch(a -> "VENDAS".equals(a) || "ERP".equals(a))) {
            return false;
        }
        try {
            return catalog.list(companyId, null, null, true, 0, 1).totalElements() > 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Construtor mínimo (testes da Fase 3): sem configuração completa nem versões. */
    public AgentProfileService(AgentProfileRepository profiles) {
        this.profiles = profiles;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AgentProfileService(AgentProfileRepository profiles, AgentSettingsRepository settings,
                               AgentLabRepository lab, KnowledgeRepository knowledge,
                               AgentConfigRepository agentConfigs, ObjectMapper mapper) {
        this.profiles = profiles;
        this.settings = settings;
        this.lab = lab;
        this.knowledge = knowledge;
        this.agentConfigs = agentConfigs;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ leitura

    public AgentsOverview overview(UUID companyId) {
        return inTenant(companyId, () -> {
            List<AgentProfile> all = profiles.findAll(companyId);
            List<ChannelLink> channels = profiles.findChannels(companyId);
            Map<UUID, AgentSettingsRepository.Metrics> metrics = settings == null ? Map.of()
                    : settings.metrics(companyId, KPI_DAYS);
            List<AgentProfileResponse> agents = all.stream()
                    .map(p -> toResponse(companyId, p, channels, metrics.get(p.id()))).toList();
            long active = all.stream().filter(AgentProfile::active).count();
            return new AgentsOverview(all.size(), active, profiles.countAiConversations(companyId, KPI_DAYS),
                    agents, channels.stream().map(ChannelView::from).toList());
        });
    }

    public AgentProfileResponse get(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            Map<UUID, AgentSettingsRepository.Metrics> metrics = settings == null ? Map.of()
                    : settings.metrics(companyId, KPI_DAYS);
            return toResponse(companyId, require(companyId, id), profiles.findChannels(companyId),
                    metrics.get(id));
        });
    }

    // ------------------------------------------------------------------ escrita

    public AgentProfileResponse create(UUID companyId, AgentProfileRequest r) {
        return inTenant(companyId, () -> {
            boolean first = profiles.findDefault(companyId).isEmpty();
            AgentProfile profile = new AgentProfile(UUID.randomUUID(), companyId, r.name().strip(),
                    blank(r.description()), blank(r.persona()), blank(r.objective()), blank(r.tone()),
                    blank(r.instructions()), avatarCategory(r.avatarCategory()), blank(r.avatarId()),
                    category(r.category()), r.rulesConversation(), r.rulesSystem(), r.rulesVoice(),
                    Boolean.TRUE.equals(r.voiceEnabled()),
                    validNext(companyId, null, r.nextAgentProfileId()), null,
                    // Agente novo nasce em rascunho; o primeiro da empresa já é o padrão e fica ligado.
                    first, first, null, null);
            AgentProfile saved = profiles.save(profile);
            if (settings != null && r.settings() != null) {
                settings.save(companyId, saved.id(),
                        validate(r.settings()).withStatus(first ? AgentSettings.LIGADO : AgentSettings.RASCUNHO));
            }
            return toResponse(companyId, saved, profiles.findChannels(companyId), null);
        });
    }

    public AgentProfileResponse update(UUID companyId, UUID id, AgentProfileRequest r) {
        return update(companyId, id, r, null);
    }

    /** Salva e grava uma nova versão no histórico. */
    public AgentProfileResponse update(UUID companyId, UUID id, AgentProfileRequest r, UUID userId) {
        return inTenant(companyId, () -> {
            AgentProfile current = require(companyId, id);
            boolean active = r.active() == null ? current.active() : r.active();
            if (current.isDefault() && !active) {
                throw new AiAgentValidationException("O agente padrão não pode ser desativado.");
            }
            AgentProfile updated = new AgentProfile(id, companyId, r.name().strip(), blank(r.description()),
                    blank(r.persona()), blank(r.objective()), blank(r.tone()), blank(r.instructions()),
                    avatarCategory(r.avatarCategory()), blank(r.avatarId()), category(r.category()),
                    r.rulesConversation(), r.rulesSystem(), r.rulesVoice(),
                    r.voiceEnabled() == null ? current.voiceEnabled() : r.voiceEnabled(),
                    validNext(companyId, id, r.nextAgentProfileId()), current.templateCode(), active,
                    current.isDefault(), current.createdAt(), current.updatedAt());
            AgentProfile saved = profiles.save(updated);
            if (settings != null && r.settings() != null) {
                AgentSettings existing = settings.find(companyId, id).orElse(AgentSettings.defaults(
                        AgentSettings.RASCUNHO));
                settings.save(companyId, id, validate(r.settings()).withStatus(existing.status()));
            }
            if (lab != null) {
                lab.addVersion(companyId, id, snapshot(companyId, saved), userId);
            }
            return toResponse(companyId, saved, profiles.findChannels(companyId), null);
        });
    }

    /** Liga/desliga simples (Fase 3): LIGADO ou PAUSADO. */
    public AgentProfileResponse setActive(UUID companyId, UUID id, boolean active) {
        return changeStatus(companyId, id, active ? AgentSettings.LIGADO : AgentSettings.PAUSADO);
    }

    /**
     * Muda o status. LIGADO exige prontidão sem bloqueadores (senão 422).
     * SÓ EM FLUXOS não ocupa número: o agente sai dos números vinculados.
     */
    public AgentProfileResponse changeStatus(UUID companyId, UUID id, String status) {
        String s = status == null ? "" : status.strip().toUpperCase();
        if (!AgentSettings.STATUSES.contains(s)) {
            throw new AiAgentValidationException("Status inválido: " + status);
        }
        return inTenant(companyId, () -> {
            AgentProfile p = require(companyId, id);
            if (p.isDefault() && !AgentSettings.LIGADO.equals(s)) {
                throw new AiAgentValidationException(
                        "O agente padrão atende os números sem vínculo e precisa ficar ligado.");
            }
            if (AgentSettings.LIGADO.equals(s)) {
                List<String> blockers = readinessOf(companyId, p).blockers().stream()
                        .filter(b -> !b.ok()).map(ReadinessItem::code).toList();
                if (!blockers.isEmpty()) {
                    throw new AiAgentNotReadyException(blockers);
                }
            }
            if (settings != null) {
                settings.updateStatus(companyId, id, s);
                if (AgentSettings.SO_EM_FLUXOS.equals(s)) {
                    settings.unlinkChannels(companyId, id);
                }
            } else {
                profiles.save(copy(p, AgentSettings.isActiveStatus(s), p.isDefault()));
            }
            return toResponse(companyId, require(companyId, id), profiles.findChannels(companyId), null);
        });
    }

    /** Torna este agente o padrão da empresa (fallback dos números sem vínculo). */
    public AgentProfileResponse makeDefault(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            AgentProfile p = require(companyId, id);
            AgentProfile saved = profiles.save(copy(p, true, true));
            if (settings != null) {
                settings.updateStatus(companyId, id, AgentSettings.LIGADO);
            }
            return toResponse(companyId, saved, profiles.findChannels(companyId), null);
        });
    }

    public void delete(UUID companyId, UUID id) {
        inTenant(companyId, () -> {
            AgentProfile p = require(companyId, id);
            if (p.isDefault()) {
                throw new AiAgentValidationException(
                        "O agente padrão não pode ser excluído. Defina outro como padrão antes.");
            }
            if (profiles.usedByEmailCampaign(companyId, id)) {
                throw new AiAgentValidationException(
                        "Este agente escreve os e-mails de uma campanha. Troque o agente da campanha antes de excluir.");
            }
            profiles.delete(companyId, id);
            return null;
        });
    }

    /** Cópia em rascunho, sem números vinculados. */
    public AgentProfileResponse duplicate(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            AgentProfile p = require(companyId, id);
            AgentProfile copy = new AgentProfile(UUID.randomUUID(), companyId, cut(p.name() + " (cópia)", 120),
                    p.description(), p.persona(), p.objective(), p.tone(), p.instructions(), p.avatarCategory(),
                    p.avatarId(), p.category(), p.rulesConversation(), p.rulesSystem(), p.rulesVoice(),
                    p.voiceEnabled(), p.nextAgentProfileId(), p.templateCode(), false, false, null, null);
            AgentProfile saved = profiles.save(copy);
            if (settings != null) {
                settings.find(companyId, id).ifPresent(s -> settings.save(companyId, saved.id(),
                        withLastTested(s.withStatus(AgentSettings.RASCUNHO), null)));
            }
            return toResponse(companyId, saved, profiles.findChannels(companyId), null);
        });
    }

    /** Cria um agente (em rascunho) a partir de uma IA pronta e encadeia com o próximo template, se já existir. */
    public AgentProfileResponse cloneTemplate(UUID companyId, String templateCode) {
        AgentTemplate t = AgentTemplateCatalog.find(templateCode)
                .orElseThrow(() -> new AiAgentNotFoundException("IA pronta não encontrada: " + templateCode));
        return inTenant(companyId, () -> {
            List<AgentProfile> existing = profiles.findAll(companyId);
            UUID next = t.nextTemplateCode() == null ? null : existing.stream()
                    .filter(p -> t.nextTemplateCode().equals(p.templateCode()))
                    .map(AgentProfile::id).findFirst().orElse(null);
            boolean email = "EMAIL".equals(t.category());
            // Agente de e-mail nunca é o padrão: o padrão atende o WhatsApp.
            boolean first = !email && profiles.findDefault(companyId).isEmpty();
            AgentProfile profile = new AgentProfile(UUID.randomUUID(), companyId, t.setup().agentName(),
                    t.description(), t.persona(), t.objective(), t.tone(), t.instructions(), t.avatarCategory(),
                    t.avatarId(), t.category(), t.rulesConversation(), t.rulesSystem(), t.rulesVoice(), false, next,
                    t.code(), first, first, null, null);
            AgentProfile saved = profiles.save(profile);
            // Nasce configurado para o papel: saudação, comportamento, apps, limites, espera e memória.
            if (settings != null) {
                settings.save(companyId, saved.id(),
                        t.settings(email ? AgentSettings.SO_EM_FLUXOS
                                : first ? AgentSettings.LIGADO : AgentSettings.RASCUNHO));
            }
            return toResponse(companyId, saved, profiles.findChannels(companyId), null);
        });
    }

    // ------------------------------------------------------------------ prontidão

    public Readiness readiness(UUID companyId, UUID id) {
        return inTenant(companyId, () -> readinessOf(companyId, require(companyId, id)));
    }

    private Readiness readinessOf(UUID companyId, AgentProfile p) {
        AgentSettings s = settings == null ? AgentSettings.defaults(AgentSettings.RASCUNHO)
                : settings.find(companyId, p.id()).orElse(AgentSettings.defaults(AgentSettings.RASCUNHO));
        List<ChannelLink> channels = profiles.findChannels(companyId).stream()
                .filter(c -> "WHATSAPP".equals(c.type())).toList();
        boolean hasChannel = channels.stream().anyMatch(c -> p.id().equals(c.agentProfileId())
                || (p.isDefault() && c.agentProfileId() == null));
        boolean hasInstructions = notBlank(p.instructions()) || notBlank(p.persona())
                || !p.rulesConversation().isEmpty();
        boolean aiEnabled = agentConfigs == null || agentConfigs.findByCompanyId(companyId)
                .map(AgentConfig::canAutoReply).orElse(false);
        boolean hasKnowledge = knowledge == null || knowledge.countActiveDocuments(companyId) > 0
                || catalogAnswers(companyId, s);

        boolean emailAgent = p.isEmailAgent();
        boolean hasMail = mail == null || mail.isConfigured(companyId);
        List<ReadinessItem> blockers = List.of(
                emailAgent
                        ? new ReadinessItem("NO_MAIL", "Configure o e-mail da empresa (Configurações → E-mail)", hasMail)
                        : new ReadinessItem("NO_CHANNEL", "Vincule um número de WhatsApp a este agente", hasChannel),
                new ReadinessItem("EMPTY_INSTRUCTIONS", "Escreva as instruções do agente", hasInstructions),
                new ReadinessItem("AI_DISABLED",
                        "Ligue a IA e a auto-resposta na configuração geral do agente", aiEnabled));
        List<ReadinessItem> recommendations = List.of(
                new ReadinessItem("NO_INTENTS", "Cadastre as intenções que o agente deve reconhecer",
                        !s.intents().isEmpty()),
                new ReadinessItem("NOT_TESTED", "Teste o agente antes de ligar", s.lastTestedAt() != null),
                new ReadinessItem("NO_KNOWLEDGE", "Preencha a base de conhecimento", hasKnowledge),
                new ReadinessItem("NO_GREETING", "Defina uma saudação de abertura", emailAgent || notBlank(s.greetingMessage())));
        long ok = blockers.stream().filter(ReadinessItem::ok).count()
                + recommendations.stream().filter(ReadinessItem::ok).count();
        int total = blockers.size() + recommendations.size();
        return new Readiness((int) Math.round(ok * 100.0 / total), blockers, recommendations);
    }

    // ------------------------------------------------------------------ versões

    public List<VersionView> versions(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            require(companyId, id);
            return lab == null ? List.<VersionView>of() : lab.versions(companyId, id).stream()
                    .map(this::versionView).toList();
        });
    }

    /** Restaura uma versão: aplica o retrato salvo e grava uma nova versão (nada se perde). */
    public AgentProfileResponse restore(UUID companyId, UUID id, UUID versionId, UUID userId) {
        AgentLabRepository.Version v = inTenant(companyId, () -> lab.version(companyId, id, versionId)
                .orElseThrow(() -> new AiAgentNotFoundException("Versão não encontrada.")));
        AgentProfileRequest request;
        try {
            request = mapper.readValue(v.snapshotJson(), AgentProfileRequest.class);
        } catch (JsonProcessingException e) {
            throw new AiAgentValidationException("Versão salva ilegível; não dá para restaurar.");
        }
        return update(companyId, id, request, userId);
    }

    private VersionView versionView(AgentLabRepository.Version v) {
        Map<String, Object> snapshot;
        try {
            snapshot = mapper.readValue(v.snapshotJson(), new TypeReference<LinkedHashMap<String, Object>>() { });
        } catch (JsonProcessingException e) {
            snapshot = Map.of();
        }
        return new VersionView(v.id(), v.versionNumber(), v.createdBy(), v.createdAt(), snapshot);
    }

    private String snapshot(UUID companyId, AgentProfile p) {
        AgentSettings s = settings == null ? null : settings.find(companyId, p.id()).orElse(null);
        AgentProfileRequest r = new AgentProfileRequest(p.name(), p.description(), p.persona(), p.objective(),
                p.tone(), p.instructions(), p.avatarCategory(), p.avatarId(), p.category(), p.rulesConversation(),
                p.rulesSystem(), p.rulesVoice(), p.voiceEnabled(), p.nextAgentProfileId(), null, s);
        try {
            return mapper.writeValueAsString(r);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao gravar versão do agente", e);
        }
    }

    // ------------------------------------------------------------------ sender.agent v1

    public SenderAgentFile export(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            AgentProfile p = require(companyId, id);
            AgentSettings s = settings == null ? AgentSettings.defaults(AgentSettings.RASCUNHO)
                    : settings.find(companyId, id).orElse(AgentSettings.defaults(AgentSettings.RASCUNHO));
            String avatar = s.avatarUrl() != null ? s.avatarUrl()
                    : p.avatarCategory() + ":" + Objects.toString(p.avatarId(), "");
            SenderAgent agent = new SenderAgent(p.name(), avatar, p.description(), s.modelName(), s.temperature(),
                    p.instructions(), s.greetingMessage(), s.toneOfVoice(), s.responseLength(),
                    s.behaviorFlags().useEmojis(), s.languageMode(), s.behaviorFlags().handoffOnUnknown(),
                    s.memoryWindow(), "HORARIO_COMERCIAL_CONTA".equals(s.businessHoursMode()) ? "account" : null,
                    s.outOfHoursAction(), s.forbiddenTopics(), s.maxFallbackAttempts(), s.typingWaitSeconds(),
                    s.behaviorFlags().understandAudio(), s.behaviorFlags().canSchedule(),
                    s.behaviorFlags().replyWithAudio(), s.voiceName(), s.answerCalls(), s.callVoice(),
                    s.callPace(), s.intents());
            Map<String, Object> references = new LinkedHashMap<>();
            references.put("category", p.category());
            references.put("templateCode", p.templateCode());
            references.put("persona", p.persona());
            references.put("objective", p.objective());
            references.put("rulesConversation", p.rulesConversation());
            references.put("rulesSystem", p.rulesSystem());
            references.put("rulesVoice", p.rulesVoice());
            references.put("connectedAppCategories", s.connectedAppCategories());
            references.put("debounceMessages", s.behaviorFlags().debounceMessages());
            return new SenderAgentFile(EXPORT_FORMAT, EXPORT_VERSION, Instant.now(), agent, references, List.of());
        });
    }

    public AgentProfileResponse importJson(UUID companyId, SenderAgentFile file) {
        if (file == null || !EXPORT_FORMAT.equals(file.format())) {
            throw new AiAgentValidationException("Arquivo inválido: o formato precisa ser \"sender.agent\".");
        }
        if (file.version() != EXPORT_VERSION) {
            throw new AiAgentValidationException("Versão do arquivo não suportada: " + file.version());
        }
        SenderAgent a = file.agent();
        if (a == null || a.name() == null || a.name().isBlank()) {
            throw new AiAgentValidationException("Arquivo de agente inválido: falta o nome.");
        }
        Map<String, Object> ref = file.references() == null ? Map.of() : file.references();
        String avatarCategory = "ROBOS";
        String avatarId = null;
        String avatarUrl = null;
        if (a.avatar() != null && a.avatar().startsWith("http")) {
            avatarUrl = a.avatar();
        } else if (a.avatar() != null && a.avatar().contains(":")) {
            String[] parts = a.avatar().split(":", 2);
            if (AgentProfile.AVATAR_CATEGORIES.contains(parts[0])) {
                avatarCategory = parts[0];
                avatarId = blank(parts[1]);
            }
        }
        String category = ref.get("category") instanceof String c && AgentProfile.CATEGORIES.contains(c)
                ? c : "ATENDIMENTO";
        AgentSettings imported = validate(new AgentSettings(AgentSettings.RASCUNHO, avatarUrl,
                a.model() == null ? "gpt-4o-mini" : a.model(),
                a.temperature() == null ? new BigDecimal("0.50") : a.temperature(), a.greeting(),
                or(a.tone(), "AMIGAVEL"), or(a.length(), "EQUILIBRADAS"), or(a.language(), "SEGUIR_CANAL"),
                a.memory() == null ? 20 : a.memory(),
                new BehaviorFlags(Boolean.TRUE.equals(a.useEmojis()), !Boolean.FALSE.equals(a.fallbackToHuman()),
                        Boolean.TRUE.equals(a.agendaEnabled()), !Boolean.FALSE.equals(ref.get("debounceMessages")),
                        !Boolean.FALSE.equals(a.understandAudio()), Boolean.TRUE.equals(a.voiceReply())),
                a.businessHoursConfigId() != null ? "HORARIO_COMERCIAL_CONTA" : "QUALQUER_HORA",
                or(a.outOfHours(), "AVISAR"), a.typingWaitSeconds(), a.forbiddenSubjects(), a.attemptLimit(), null,
                false, or(a.voice(), "coral"), Boolean.TRUE.equals(a.answerCalls()), or(a.callVoice(), "marin"),
                or(a.callPace(), "normal"), a.intents(), strings(ref.get("connectedAppCategories"))));
        AgentProfileRequest request = new AgentProfileRequest(cut(a.name().strip(), 120), a.description(),
                (String) ref.get("persona"), (String) ref.get("objective"), null, a.instructions(), avatarCategory,
                avatarId, category, strings(ref.get("rulesConversation")), strings(ref.get("rulesSystem")),
                strings(ref.get("rulesVoice")), Boolean.TRUE.equals(a.voiceReply()), null, null, imported);
        return create(companyId, request);
    }

    // ------------------------------------------------------------------ canais

    /** Vincula (ou desvincula, com {@code agentProfileId} nulo) um número ao agente. */
    public List<ChannelView> linkChannel(UUID companyId, UUID channelId, UUID agentProfileId) {
        return inTenant(companyId, () -> {
            List<ChannelLink> channels = profiles.findChannels(companyId);
            if (channels.stream().noneMatch(c -> c.channelId().equals(channelId))) {
                throw new AiAgentNotFoundException("Canal não encontrado.");
            }
            if (agentProfileId != null) {
                require(companyId, agentProfileId);
                if (settings != null && settings.find(companyId, agentProfileId)
                        .map(s -> AgentSettings.SO_EM_FLUXOS.equals(s.status())).orElse(false)) {
                    throw new AiAgentValidationException(
                            "Agente \"só em fluxos\" não ocupa número. Ligue o agente para vinculá-lo.");
                }
            }
            profiles.linkChannel(companyId, channelId, agentProfileId);
            return profiles.findChannels(companyId).stream().map(ChannelView::from).toList();
        });
    }

    // ------------------------------------------------------------------ validação

    /** Valida e normaliza a configuração completa vinda da tela ou de um arquivo. */
    static AgentSettings validate(AgentSettings s) {
        String model = or(s.modelName(), "gpt-4o-mini");
        if (!AgentSettings.MODELS.contains(model)) {
            throw new AiAgentValidationException("Modelo não suportado: " + model);
        }
        BigDecimal temperature = s.temperature() == null ? new BigDecimal("0.50") : s.temperature();
        if (temperature.compareTo(BigDecimal.ZERO) < 0 || temperature.compareTo(new BigDecimal("2")) > 0) {
            throw new AiAgentValidationException("A criatividade (temperatura) vai de 0 a 2.");
        }
        check(AgentSettings.TONES, or(s.toneOfVoice(), "AMIGAVEL"), "Tom de voz");
        check(AgentSettings.LENGTHS, or(s.responseLength(), "EQUILIBRADAS"), "Tamanho das respostas");
        check(AgentSettings.LANGUAGES, or(s.languageMode(), "SEGUIR_CANAL"), "Idioma");
        check(AgentSettings.HOURS_MODES, or(s.businessHoursMode(), "QUALQUER_HORA"), "Horário de atendimento");
        check(AgentSettings.OUT_OF_HOURS, or(s.outOfHoursAction(), "AVISAR"), "Fora do horário");
        int memory = s.memoryWindow() == 0 ? 20 : s.memoryWindow();
        if (!AgentSettings.MEMORY_WINDOWS.contains(memory)) {
            throw new AiAgentValidationException("Memória da conversa: escolha 10, 20 ou 40 mensagens.");
        }
        List<String> forbidden = cleanList(s.forbiddenTopics(), 200);
        if (forbidden.size() > AgentSettings.MAX_FORBIDDEN_TOPICS) {
            throw new AiAgentValidationException("Limite de " + AgentSettings.MAX_FORBIDDEN_TOPICS
                    + " assuntos proibidos.");
        }
        Set<String> apps = new HashSet<>();
        for (String code : s.connectedAppCategories()) {
            if (AgentAppCategories.find(code).isEmpty()) {
                throw new AiAgentValidationException("Categoria de app desconhecida: " + code);
            }
            apps.add(code);
        }
        if (s.typingWaitSeconds() != null && (s.typingWaitSeconds() < 0 || s.typingWaitSeconds() > 120)) {
            throw new AiAgentValidationException("Espera de digitação: de 0 a 120 segundos.");
        }
        if (s.maxFallbackAttempts() != null && (s.maxFallbackAttempts() < 1 || s.maxFallbackAttempts() > 10)) {
            throw new AiAgentValidationException("Limite de tentativas: de 1 a 10.");
        }
        if (s.intents().size() > 50) {
            throw new AiAgentValidationException("Limite de 50 intenções por agente.");
        }
        return new AgentSettings(s.status() == null ? AgentSettings.RASCUNHO : s.status(), blank(s.avatarUrl()),
                model, temperature, blank(s.greetingMessage()), or(s.toneOfVoice(), "AMIGAVEL"),
                or(s.responseLength(), "EQUILIBRADAS"), or(s.languageMode(), "SEGUIR_CANAL"), memory,
                s.behaviorFlags(), or(s.businessHoursMode(), "QUALQUER_HORA"), or(s.outOfHoursAction(), "AVISAR"),
                s.typingWaitSeconds(), forbidden, s.maxFallbackAttempts(), s.lastTestedAt(),
                s.shadowModeEnabled(), or(s.voiceName(), "coral"), s.answerCalls(), or(s.callVoice(), "marin"),
                or(s.callPace(), "normal"), s.intents(), new ArrayList<>(apps));
    }

    // ------------------------------------------------------------------ apoio

    private AgentProfile require(UUID companyId, UUID id) {
        return profiles.findById(companyId, id)
                .orElseThrow(() -> new AiAgentNotFoundException("Agente de IA não encontrado."));
    }

    /** Próximo agente precisa existir na empresa e não pode fechar um ciclo. */
    private UUID validNext(UUID companyId, UUID selfId, UUID nextId) {
        if (nextId == null) {
            return null;
        }
        if (nextId.equals(selfId)) {
            throw new AiAgentValidationException("Um agente não pode passar a conversa para ele mesmo.");
        }
        Set<UUID> seen = new HashSet<>();
        UUID cursor = nextId;
        while (cursor != null) {
            if (selfId != null && cursor.equals(selfId) || !seen.add(cursor)) {
                throw new AiAgentValidationException("O encadeamento de agentes formaria um ciclo.");
            }
            cursor = require(companyId, cursor).nextAgentProfileId();
        }
        return nextId;
    }

    private AgentProfileResponse toResponse(UUID companyId, AgentProfile p, List<ChannelLink> channels,
                                            AgentSettingsRepository.Metrics metrics) {
        AgentSettings s = settings == null ? null : settings.find(companyId, p.id()).orElse(null);
        return AgentProfileResponse.from(p, channels.stream()
                .filter(c -> p.id().equals(c.agentProfileId()))
                .map(ChannelView::from).toList(), s, metrics);
    }

    private static AgentProfile copy(AgentProfile p, boolean active, boolean isDefault) {
        return new AgentProfile(p.id(), p.companyId(), p.name(), p.description(), p.persona(), p.objective(),
                p.tone(), p.instructions(), p.avatarCategory(), p.avatarId(), p.category(), p.rulesConversation(),
                p.rulesSystem(), p.rulesVoice(), p.voiceEnabled(), p.nextAgentProfileId(), p.templateCode(),
                active, isDefault, p.createdAt(), Instant.now());
    }

    private static AgentSettings withLastTested(AgentSettings s, Instant at) {
        return new AgentSettings(s.status(), s.avatarUrl(), s.modelName(), s.temperature(), s.greetingMessage(),
                s.toneOfVoice(), s.responseLength(), s.languageMode(), s.memoryWindow(), s.behaviorFlags(),
                s.businessHoursMode(), s.outOfHoursAction(), s.typingWaitSeconds(), s.forbiddenTopics(),
                s.maxFallbackAttempts(), at, s.shadowModeEnabled(), s.voiceName(), s.answerCalls(), s.callVoice(),
                s.callPace(), s.intents(), s.connectedAppCategories());
    }

    static String category(String value) {
        if (value == null || value.isBlank()) {
            return "ATENDIMENTO";
        }
        String v = value.strip().toUpperCase();
        if (!AgentProfile.CATEGORIES.contains(v)) {
            throw new AiAgentValidationException("Categoria inválida: " + value);
        }
        return v;
    }

    static String avatarCategory(String value) {
        if (value == null || value.isBlank()) {
            return "ROBOS";
        }
        String v = value.strip().toUpperCase();
        if (!AgentProfile.AVATAR_CATEGORIES.contains(v)) {
            throw new AiAgentValidationException("Categoria de avatar inválida: " + value);
        }
        return v;
    }

    private static void check(Set<String> allowed, String value, String label) {
        if (!allowed.contains(value)) {
            throw new AiAgentValidationException(label + " inválido: " + value);
        }
    }

    private static List<String> cleanList(List<String> items, int max) {
        return items.stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty())
                .map(s -> cut(s, max)).distinct().toList();
    }

    @SuppressWarnings("unchecked")
    private static List<String> strings(Object value) {
        if (value instanceof List<?> list) {
            return ((List<Object>) list).stream().filter(String.class::isInstance).map(String.class::cast).toList();
        }
        return List.of();
    }

    private static String or(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static String cut(String v, int max) {
        return v.length() > max ? v.substring(0, max) : v;
    }

    static <T> T inTenant(UUID companyId, Supplier<T> work) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            return work.get();
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clearCompanyId();
            }
        }
    }

    Optional<AgentSettings> settingsOf(UUID companyId, UUID id) {
        return settings == null ? Optional.empty() : settings.find(companyId, id);
    }
}
