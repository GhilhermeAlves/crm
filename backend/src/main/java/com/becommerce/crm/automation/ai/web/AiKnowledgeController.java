package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AnswerQuestionRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.KnowledgeDocumentRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.KnowledgeDocumentResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.UnansweredQuestionResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqSaveRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqSuggestionsResponse;
import com.becommerce.crm.automation.ai.application.service.KnowledgeFaqService;
import com.becommerce.crm.automation.ai.application.service.KnowledgeService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SourceUrlRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.TopicRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.TopicView;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Base de conhecimento dos agentes e fila de perguntas sem resposta (Fase 3). */
@RestController
@PreAuthorize("hasAuthority('ai:agent-config')")
public class AiKnowledgeController {

    private final KnowledgeService knowledge;
    private final KnowledgeFaqService faqs;

    public AiKnowledgeController(KnowledgeService knowledge, KnowledgeFaqService faqs) {
        this.knowledge = knowledge;
        this.faqs = faqs;
    }

    /** Perguntas e respostas sugeridas pela IA a partir do documento, para revisão (não grava). */
    @PostMapping("/api/v1/ai/knowledge/{id}/faq-suggestions")
    public FaqSuggestionsResponse suggestFaqs(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return faqs.suggest(AiAgentProfileController.company(user), user.userId(), id);
    }

    /** Grava como FAQ as perguntas aprovadas, no mesmo agente e assunto do documento. */
    @PostMapping("/api/v1/ai/knowledge/{id}/faqs")
    public ResponseEntity<List<KnowledgeDocumentResponse>> saveFaqs(@PathVariable UUID id,
                                                                    @Valid @RequestBody FaqSaveRequest request,
                                                                    @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(faqs.save(AiAgentProfileController.company(user), id, request.items()));
    }

    @GetMapping("/api/v1/ai/knowledge")
    public List<KnowledgeDocumentResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return knowledge.documents(AiAgentProfileController.company(user));
    }

    @PostMapping("/api/v1/ai/knowledge")
    public ResponseEntity<KnowledgeDocumentResponse> create(@Valid @RequestBody KnowledgeDocumentRequest request,
                                                            @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(knowledge.create(AiAgentProfileController.company(user), request));
    }

    @PutMapping("/api/v1/ai/knowledge/{id}")
    public KnowledgeDocumentResponse update(@PathVariable UUID id, @Valid @RequestBody KnowledgeDocumentRequest request,
                                            @AuthenticationPrincipal CurrentUser user) {
        return knowledge.update(AiAgentProfileController.company(user), id, request);
    }

    @DeleteMapping("/api/v1/ai/knowledge/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        knowledge.delete(AiAgentProfileController.company(user), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/ai/knowledge/topics")
    public List<TopicView> topics(@RequestParam(required = false) UUID agentProfileId,
                                  @AuthenticationPrincipal CurrentUser user) {
        return knowledge.topics(AiAgentProfileController.company(user), agentProfileId);
    }

    @PostMapping("/api/v1/ai/knowledge/topics")
    public ResponseEntity<TopicView> addTopic(@Valid @RequestBody TopicRequest request,
                                              @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                knowledge.addTopic(AiAgentProfileController.company(user), request.agentProfileId(), request.name()));
    }

    @DeleteMapping("/api/v1/ai/knowledge/topics/{id}")
    public ResponseEntity<Void> deleteTopic(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        knowledge.deleteTopic(AiAgentProfileController.company(user), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/api/v1/ai/knowledge/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<KnowledgeDocumentResponse> upload(@RequestPart("file") MultipartFile file,
                                                            @RequestParam(required = false) UUID agentProfileId,
                                                            @RequestParam(required = false) UUID topicId,
                                                            @AuthenticationPrincipal CurrentUser user)
            throws java.io.IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(knowledge.upload(
                AiAgentProfileController.company(user), agentProfileId, topicId, file.getBytes(),
                file.getContentType(), file.getOriginalFilename()));
    }

    @PostMapping("/api/v1/ai/knowledge/site")
    public ResponseEntity<KnowledgeDocumentResponse> site(@Valid @RequestBody SourceUrlRequest request,
                                                          @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(knowledge.addSource(AiAgentProfileController.company(user), "SITE", request));
    }

    @PostMapping("/api/v1/ai/knowledge/youtube")
    public ResponseEntity<KnowledgeDocumentResponse> youtube(@Valid @RequestBody SourceUrlRequest request,
                                                             @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(knowledge.addSource(AiAgentProfileController.company(user), "YOUTUBE", request));
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/unanswered-questions")
    public List<UnansweredQuestionResponse> agentQuestions(@PathVariable UUID id,
                                                           @AuthenticationPrincipal CurrentUser user) {
        return knowledge.agentQuestions(AiAgentProfileController.company(user), id);
    }

    @GetMapping("/api/v1/ai/unanswered-questions")
    public List<UnansweredQuestionResponse> questions(@RequestParam(required = false) String status,
                                                      @AuthenticationPrincipal CurrentUser user) {
        return knowledge.questions(AiAgentProfileController.company(user), status);
    }

    @PostMapping("/api/v1/ai/unanswered-questions/{id}/answer")
    public UnansweredQuestionResponse answer(@PathVariable UUID id, @Valid @RequestBody AnswerQuestionRequest request,
                                             @AuthenticationPrincipal CurrentUser user) {
        return knowledge.answer(AiAgentProfileController.company(user), id, request.answer());
    }

    @PostMapping("/api/v1/ai/unanswered-questions/{id}/ignore")
    public UnansweredQuestionResponse ignore(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return knowledge.ignore(AiAgentProfileController.company(user), id);
    }
}
