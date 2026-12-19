package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.KnowledgeDocumentRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.KnowledgeDocumentResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.UnansweredQuestionResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SourceUrlRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.TopicView;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.AiAgentNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.becommerce.crm.automation.ai.domain.UnansweredQuestion;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Base de conhecimento (textos e FAQs que alimentam o KnowledgeRetriever) e a
 * fila de perguntas que o agente não soube responder. Responder uma pergunta
 * cria uma FAQ na base, para o agente acertar da próxima vez.
 */
@Service
public class KnowledgeService {

    /** Arquivos longos agora são divididos em trechos (V216), então cabem bem mais que os 20 mil de antes. */
    static final int MAX_FILE_CHARS = 200_000;

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    private static final Set<String> QUESTION_STATUSES = Set.of("OPEN", "ANSWERED", "IGNORED");
    static final int QUESTION_MAX = 1000;

    private final KnowledgeRepository knowledge;
    private final AgentProfileRepository profiles;
    private AiFileReader fileReader;

    public KnowledgeService(KnowledgeRepository knowledge, AgentProfileRepository profiles) {
        this.knowledge = knowledge;
        this.profiles = profiles;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setFileReader(AiFileReader fileReader) {
        this.fileReader = fileReader;
    }

    // ------------------------------------------------------------------ Fase 3.1: assuntos e fontes

    public List<TopicView> topics(UUID companyId, UUID agentProfileId) {
        return inTenant(companyId, () -> knowledge.topics(companyId, agentProfileId).stream()
                .map(t -> new TopicView(t.id(), t.agentProfileId(), t.name(), t.createdAt())).toList());
    }

    public TopicView addTopic(UUID companyId, UUID agentProfileId, String name) {
        return inTenant(companyId, () -> {
            KnowledgeRepository.Topic t = knowledge.addTopic(companyId, agent(companyId, agentProfileId),
                    name.strip());
            return new TopicView(t.id(), t.agentProfileId(), t.name(), t.createdAt());
        });
    }

    public void deleteTopic(UUID companyId, UUID id) {
        inTenant(companyId, () -> {
            knowledge.deleteTopic(companyId, id);
            return null;
        });
    }

    /**
     * Arquivo enviado: TXT entra direto; PDF e imagem passam pelo leitor de arquivos
     * da IA (texto do PDF sem custo; imagem e PDF escaneado custam crédito).
     */
    public KnowledgeDocumentResponse upload(UUID companyId, UUID agentProfileId, UUID topicId, byte[] data,
                                            String mimeType, String fileName) {
        String type = mimeType == null ? "" : mimeType.toLowerCase(java.util.Locale.ROOT);
        String content;
        if (type.startsWith("text/")) {
            content = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        } else if (fileReader != null) {
            content = fileReader.read(data, type, fileName);
        } else {
            throw new AiAgentValidationException("Leitura de arquivos indisponível.");
        }
        if (content.isBlank()) {
            throw new AiAgentValidationException("Não encontramos texto neste arquivo.");
        }
        String title = fileName == null || fileName.isBlank() ? "Arquivo" : fileName.strip();
        String body = content.length() > MAX_FILE_CHARS ? content.substring(0, MAX_FILE_CHARS) : content;
        return inTenant(companyId, () -> KnowledgeDocumentResponse.from(knowledge.saveDocument(
                new KnowledgeDocument(UUID.randomUUID(), companyId, agent(companyId, agentProfileId),
                        cut(title, 200), body.strip(), "FILE", true, null, topicId, null, "READY"))));
    }

    /**
     * Site ou vídeo do YouTube: a fonte fica registrada como "processando" e fora das
     * buscas do agente até o conteúdo ser extraído (o rastreador ainda não existe).
     */
    public KnowledgeDocumentResponse addSource(UUID companyId, String sourceType, SourceUrlRequest r) {
        String type = sourceType(sourceType);
        if (!"SITE".equals(type) && !"YOUTUBE".equals(type)) {
            throw new AiAgentValidationException("Tipo de fonte inválido.");
        }
        String url = r.url().strip();
        if (!url.matches("(?i)https?://\\S+")) {
            throw new AiAgentValidationException("Informe um endereço começando com http:// ou https://.");
        }
        if ("YOUTUBE".equals(type) && !url.matches("(?i)https?://(www\\.|m\\.)?(youtube\\.com|youtu\\.be)/\\S+")) {
            throw new AiAgentValidationException("Informe um link do YouTube.");
        }
        String title = r.title() == null || r.title().isBlank() ? url : r.title().strip();
        return inTenant(companyId, () -> KnowledgeDocumentResponse.from(knowledge.saveDocument(
                new KnowledgeDocument(UUID.randomUUID(), companyId, agent(companyId, r.agentProfileId()),
                        cut(title, 200), url, type, true, null, r.topicId(), url, "PROCESSING"))));
    }

    /** Perguntas sem resposta do agente nos últimos 90 dias. */
    /** Divide em trechos um documento gravado antes da V216 (job de reprocessamento). */
    public boolean rechunk(UUID companyId, UUID documentId) {
        return inTenant(companyId, () -> knowledge.rechunk(companyId, documentId));
    }

    public List<UnansweredQuestionResponse> agentQuestions(UUID companyId, UUID agentProfileId) {
        return inTenant(companyId, () -> knowledge.recentQuestions(companyId, agentProfileId, 90).stream()
                .map(UnansweredQuestionResponse::from).toList());
    }


    public List<KnowledgeDocumentResponse> documents(UUID companyId) {
        return inTenant(companyId, () -> knowledge.findDocuments(companyId).stream()
                .map(KnowledgeDocumentResponse::from).toList());
    }

    public KnowledgeDocumentResponse create(UUID companyId, KnowledgeDocumentRequest r) {
        return inTenant(companyId, () -> KnowledgeDocumentResponse.from(knowledge.saveDocument(
                new KnowledgeDocument(UUID.randomUUID(), companyId, agent(companyId, r.agentProfileId()),
                        r.title().strip(), r.content().strip(), sourceType(r.sourceType()),
                        r.active() == null || r.active(), null, r.topicId(), null, "READY"))));
    }

    public KnowledgeDocumentResponse update(UUID companyId, UUID id, KnowledgeDocumentRequest r) {
        return inTenant(companyId, () -> {
            KnowledgeDocument current = knowledge.findDocument(companyId, id)
                    .orElseThrow(() -> new AiAgentNotFoundException("Documento não encontrado."));
            return KnowledgeDocumentResponse.from(knowledge.saveDocument(new KnowledgeDocument(id, companyId,
                    agent(companyId, r.agentProfileId()), r.title().strip(), r.content().strip(),
                    sourceType(r.sourceType()), r.active() == null ? current.active() : r.active(),
                    current.createdAt(), r.topicId(), current.sourceUrl(), current.processingStatus())));
        });
    }

    public void delete(UUID companyId, UUID id) {
        inTenant(companyId, () -> {
            knowledge.findDocument(companyId, id)
                    .orElseThrow(() -> new AiAgentNotFoundException("Documento não encontrado."));
            knowledge.deleteDocument(companyId, id);
            return null;
        });
    }

    public List<UnansweredQuestionResponse> questions(UUID companyId, String status) {
        String s = status == null || status.isBlank() ? null : status.strip().toUpperCase();
        if (s != null && !QUESTION_STATUSES.contains(s)) {
            throw new AiAgentValidationException("Status inválido: " + status);
        }
        return inTenant(companyId, () -> knowledge.findQuestions(companyId, s).stream()
                .map(UnansweredQuestionResponse::from).toList());
    }

    /** Responde: grava a resposta, marca ANSWERED e cria a FAQ na base. */
    public UnansweredQuestionResponse answer(UUID companyId, UUID id, String answer) {
        return inTenant(companyId, () -> {
            UnansweredQuestion q = requireQuestion(companyId, id);
            knowledge.saveDocument(new KnowledgeDocument(UUID.randomUUID(), companyId, q.agentProfileId(),
                    cut(q.questionText(), 200), answer.strip(), "FAQ", true, null));
            return UnansweredQuestionResponse.from(knowledge.saveQuestion(new UnansweredQuestion(q.id(), companyId,
                    q.agentProfileId(), q.conversationId(), q.questionText(), answer.strip(), "ANSWERED",
                    q.createdAt())));
        });
    }

    public UnansweredQuestionResponse ignore(UUID companyId, UUID id) {
        return inTenant(companyId, () -> {
            UnansweredQuestion q = requireQuestion(companyId, id);
            return UnansweredQuestionResponse.from(knowledge.saveQuestion(new UnansweredQuestion(q.id(), companyId,
                    q.agentProfileId(), q.conversationId(), q.questionText(), q.answerText(), "IGNORED",
                    q.createdAt())));
        });
    }

    /**
     * Registra a dúvida que o agente não soube responder. Usado pelo runtime:
     * nunca propaga erro e não duplica a mesma pergunta aberta na conversa.
     */
    public void recordUnanswered(UUID companyId, UUID agentProfileId, UUID conversationId, String question) {
        if (companyId == null || question == null || question.isBlank()) {
            return;
        }
        String text = cut(question.strip(), QUESTION_MAX);
        try {
            inTenant(companyId, () -> {
                if (!knowledge.existsOpenQuestion(companyId, conversationId, text)) {
                    knowledge.saveQuestion(new UnansweredQuestion(UUID.randomUUID(), companyId, agentProfileId,
                            conversationId, text, null, "OPEN", null));
                }
                return null;
            });
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar pergunta sem resposta (company={}, conversation={}): {}",
                    companyId, conversationId, e.getMessage());
        }
    }

    private UnansweredQuestion requireQuestion(UUID companyId, UUID id) {
        return knowledge.findQuestion(companyId, id)
                .orElseThrow(() -> new AiAgentNotFoundException("Pergunta não encontrada."));
    }

    private UUID agent(UUID companyId, UUID agentProfileId) {
        if (agentProfileId == null) {
            return null;
        }
        profiles.findById(companyId, agentProfileId)
                .orElseThrow(() -> new AiAgentNotFoundException("Agente de IA não encontrado."));
        return agentProfileId;
    }

    static String sourceType(String value) {
        if (value == null || value.isBlank()) {
            return "TEXT";
        }
        String v = value.strip().toUpperCase();
        if (!KnowledgeDocument.SOURCE_TYPES.contains(v)) {
            throw new AiAgentValidationException("Tipo de fonte inválido: " + value);
        }
        return v;
    }

    private static String cut(String v, int max) {
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> work) {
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
}
