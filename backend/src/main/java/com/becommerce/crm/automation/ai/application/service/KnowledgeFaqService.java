package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.agent.knowledge.KnowledgeChunker;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.KnowledgeDocumentResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqItem;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqSuggestion;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqSuggestionsResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.AiAgentNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Gera perguntas frequentes a partir de um documento da base: a IA lê o texto em partes e propõe pares de
 * pergunta e resposta, que voltam para revisão. Só as que a pessoa aprovar viram FAQ, no mesmo agente e
 * assunto do documento. Gasta créditos de IA a cada parte lida.
 */
@Service
public class KnowledgeFaqService {

    /** Texto enviado à IA em cada chamada. */
    static final int WINDOW_CHARS = 7000;
    /** Chamadas por documento: limita o custo de documentos grandes. */
    static final int MAX_WINDOWS = 3;
    static final int MAX_SUGGESTIONS = 24;
    static final int MAX_QUESTION = 200;
    static final int MAX_ANSWER = 2000;
    private static final Set<String> SOURCE_TYPES = Set.of("TEXT", "FILE");

    static final String PROMPT = """
            Você prepara a base de conhecimento de um atendente virtual de WhatsApp de uma empresa brasileira.
            Leia o trecho do documento e escreva de 3 a 8 perguntas que clientes fariam de verdade, cada uma
            com a resposta tirada SOMENTE do trecho. Pergunta curta, do jeito que o cliente escreve.
            Resposta direta, em até 3 frases, com os valores, prazos e condições exatamente como no texto.
            Não invente nada que não esteja no trecho. Se o trecho não tiver informação útil a clientes,
            devolva a lista vazia.
            Responda SOMENTE com JSON, sem texto antes ou depois, neste formato:
            {"faqs":[{"question":"Pergunta?","answer":"Resposta."}]}""";

    private final KnowledgeRepository knowledge;
    private final AiChatFailover ai;
    private final ObjectMapper mapper;

    public KnowledgeFaqService(KnowledgeRepository knowledge, AiChatFailover ai, ObjectMapper mapper) {
        this.knowledge = knowledge;
        this.ai = ai;
        this.mapper = mapper;
    }

    /** Sugestões para revisão; nada é gravado. Pula perguntas que já existem como FAQ para o mesmo agente. */
    public FaqSuggestionsResponse suggest(UUID companyId, UUID userId, UUID documentId) {
        KnowledgeDocument doc = AgentProfileService.inTenant(companyId, () -> document(companyId, documentId));
        if (!SOURCE_TYPES.contains(doc.sourceType()) || !"READY".equals(doc.processingStatus())) {
            throw new AiAgentValidationException("Só dá para gerar perguntas de textos e arquivos prontos.");
        }
        List<String> windows = windows(doc.content());
        if (windows.isEmpty()) {
            throw new AiAgentValidationException("O documento está vazio.");
        }
        Set<String> seen = AgentProfileService.inTenant(companyId, () -> existingQuestions(companyId, doc));
        List<FaqSuggestion> out = new ArrayList<>();
        int read = Math.min(windows.size(), MAX_WINDOWS);
        for (int i = 0; i < read && out.size() < MAX_SUGGESTIONS; i++) {
            AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, userId, List.of(
                    new AiProvider.ChatMessage("system", PROMPT),
                    new AiProvider.ChatMessage("user", "Documento: " + doc.title() + "\n\n" + windows.get(i))),
                    List.of(), new AiProvider.GenerationParams(null, 0.2, 1500, null))
                    .withUsage(AiUsageSource.COPILOT, "copilot.knowledge_faqs", documentId.toString()));
            for (FaqSuggestion s : parse(result == null ? null : result.content())) {
                if (out.size() < MAX_SUGGESTIONS && seen.add(normalize(s.question()))) {
                    out.add(s);
                }
            }
        }
        return new FaqSuggestionsResponse(out, windows.size() > MAX_WINDOWS);
    }

    /** Grava as perguntas aprovadas como FAQ, no mesmo agente e assunto do documento de origem. */
    public List<KnowledgeDocumentResponse> save(UUID companyId, UUID documentId, List<FaqItem> items) {
        return AgentProfileService.inTenant(companyId, () -> {
            KnowledgeDocument doc = document(companyId, documentId);
            Set<String> seen = existingQuestions(companyId, doc);
            List<KnowledgeDocumentResponse> saved = new ArrayList<>();
            for (FaqItem item : items) {
                String question = item.question().strip();
                if (!seen.add(normalize(question))) {
                    continue;
                }
                saved.add(KnowledgeDocumentResponse.from(knowledge.saveDocument(new KnowledgeDocument(
                        UUID.randomUUID(), companyId, doc.agentProfileId(), question, item.answer().strip(), "FAQ",
                        true, null, doc.topicId(), null, "READY"))));
            }
            return saved;
        });
    }

    private KnowledgeDocument document(UUID companyId, UUID documentId) {
        return knowledge.findDocument(companyId, documentId)
                .orElseThrow(() -> new AiAgentNotFoundException("Documento não encontrado."));
    }

    /** Perguntas de FAQ já cadastradas que valem para o mesmo agente (as da empresa toda incluídas). */
    private Set<String> existingQuestions(UUID companyId, KnowledgeDocument doc) {
        Set<String> out = new HashSet<>();
        for (KnowledgeDocument d : knowledge.findDocuments(companyId)) {
            boolean sameScope = d.agentProfileId() == null || Objects.equals(d.agentProfileId(), doc.agentProfileId());
            if ("FAQ".equals(d.sourceType()) && sameScope) {
                out.add(normalize(d.title()));
            }
        }
        return out;
    }

    /** Partes de até {@value #WINDOW_CHARS} caracteres, juntando os trechos do documento em ordem. */
    static List<String> windows(String content) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (KnowledgeChunker.Chunk chunk : KnowledgeChunker.split(content)) {
            if (current.length() > 0 && current.length() + 2 + chunk.content().length() > WINDOW_CHARS) {
                out.add(current.toString());
                current.setLength(0);
            }
            if (current.length() > 0) {
                current.append("\n\n");
            }
            current.append(chunk.content());
        }
        if (current.length() > 0) {
            out.add(current.toString());
        }
        return out;
    }

    List<FaqSuggestion> parse(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return List.of();
        }
        try {
            List<FaqSuggestion> out = new ArrayList<>();
            for (JsonNode n : mapper.readTree(content.substring(start, end + 1)).path("faqs")) {
                String q = n.path("question").asText("").strip();
                String a = n.path("answer").asText("").strip();
                if (!q.isEmpty() && !a.isEmpty()) {
                    out.add(new FaqSuggestion(cut(q, MAX_QUESTION), cut(a, MAX_ANSWER)));
                }
            }
            return out;
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    /** Sem acento, minúsculo, sem pontuação e espaços repetidos: "Qual o preço?" = "qual o preco". */
    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        boolean space = false;
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }
            if (Character.isLetterOrDigit(c)) {
                if (space && out.length() > 0) {
                    out.append(' ');
                }
                out.append(Character.toLowerCase(c));
                space = false;
            } else {
                space = true;
            }
        }
        return out.toString().toLowerCase(Locale.ROOT);
    }

    private static String cut(String v, int max) {
        return v.length() > max ? v.substring(0, max) : v;
    }
}
