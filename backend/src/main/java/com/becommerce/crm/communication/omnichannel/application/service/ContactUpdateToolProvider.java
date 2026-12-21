package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.contact.application.dto.request.UpdateContactRequest;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactConflictException;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.inTenant;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.prop;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.schema;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.text;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.truncate;

/**
 * Cadastro da pessoa na conversa: {@code atualizar_cadastro} grava no contato o que ela mesma informou
 * (nome, e-mail, data de nascimento e endereço). Empresa e contato vêm sempre da sessão, nunca dos argumentos
 * do modelo; sem contato, cadastra a pessoa com o nome da conversa. Campos não informados ficam como estão.
 * Telefone e documentos ficam fora: o telefone já vem do canal e documento é com a equipe.
 */
@Component
public class ContactUpdateToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(ContactUpdateToolProvider.class);

    static final String UPDATE = "atualizar_cadastro";
    static final int MAX_NAME = 100;
    static final int MAX_EMAIL = 255;
    static final int MAX_STREET = 160;
    static final int MAX_SHORT = 20;
    static final int MAX_MEDIUM = 80;

    private static final String STRING = "string";
    private static final String EMAIL = "email";
    private static final String FAILURE =
            "Não foi possível atualizar o cadastro agora. Continue o atendimento e não diga que salvou.";
    private static final String DEFAULT_CONTACT_NAME = "Contato do WhatsApp";
    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelChannelRepository channelRepository;
    private final ConversationContactResolver contacts;
    private final ContactUseCase contactUseCase;

    public ContactUpdateToolProvider(OmnichannelConversationRepository conversationRepository,
                                     OmnichannelChannelRepository channelRepository,
                                     ConversationContactResolver contacts,
                                     ContactUseCase contactUseCase) {
        this.conversationRepository = conversationRepository;
        this.channelRepository = channelRepository;
        this.contacts = contacts;
        this.contactUseCase = contactUseCase;
    }

    @Override
    public String id() {
        return "contact-update";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null;
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("nome", prop(STRING, "Primeiro nome da pessoa"));
        props.put("sobrenome", prop(STRING, "Sobrenome da pessoa"));
        props.put(EMAIL, prop(STRING, "E-mail da pessoa, exatamente como ela escreveu"));
        props.put("data_nascimento", prop(STRING, "Data de nascimento no formato dd/mm/aaaa"));
        props.put("cep", prop(STRING, "CEP"));
        props.put("rua", prop(STRING, "Rua ou avenida"));
        props.put("numero", prop(STRING, "Número do endereço"));
        props.put("complemento", prop(STRING, "Complemento (apto, bloco, casa)"));
        props.put("bairro", prop(STRING, "Bairro"));
        props.put("cidade", prop(STRING, "Cidade"));
        props.put("uf", prop(STRING, "Estado, com 2 letras (ex.: MG)"));
        return List.of(new AiProvider.ToolDefinition(UPDATE,
                "Grava no cadastro da pessoa desta conversa os dados que ela informou. Envie só os campos novos.",
                schema(props, List.of())));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of("Quando a pessoa informar e-mail, nome completo, data de nascimento ou endereço, use "
                + "atualizar_cadastro na mesma resposta, só com os campos que ela disse. Só diga que salvou depois "
                + "que a ferramenta confirmar. Se o e-mail vier inválido, peça para a pessoa conferir. Você não envia "
                + "e-mail: não prometa mandar orçamento ou confirmação por e-mail; diga que o e-mail ficou no "
                + "cadastro e passe o orçamento aqui na conversa.");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Map<String, Object> args = call.arguments() == null ? Map.of() : call.arguments();
        try {
            return update(session, args);
        } catch (ContactConflictException e) {
            return "Esse e-mail já está no cadastro de outra pessoa. Peça para a pessoa conferir o e-mail.";
        } catch (ContactValidationException e) {
            return "Cadastro não atualizado: " + e.getMessage();
        } catch (RuntimeException e) {
            log.warn("[AGENT][CONTACT] falha em {} (company={}, conversation={}): {}", call.name(),
                    session.companyId(), session.conversationId(), e.getMessage());
            return FAILURE;
        }
    }

    private String update(AgentToolSession session, Map<String, Object> args) {
        List<String> problems = new ArrayList<>();
        String email = email(text(args.get(EMAIL)), problems);
        LocalDate birthDate = birthDate(text(args.get("data_nascimento")), problems);
        String state = state(text(args.get("uf")), problems);
        UpdateContactRequest request = new UpdateContactRequest(
                truncate(text(args.get("nome")), MAX_NAME), truncate(text(args.get("sobrenome")), MAX_NAME), email,
                null, null, null, birthDate, null, null, null, null, null, null,
                truncate(text(args.get("cep")), MAX_SHORT), truncate(text(args.get("rua")), MAX_STREET),
                truncate(text(args.get("numero")), MAX_SHORT), truncate(text(args.get("complemento")), MAX_MEDIUM),
                truncate(text(args.get("bairro")), MAX_MEDIUM), truncate(text(args.get("cidade")), MAX_MEDIUM),
                state, null, null, null, null, null, null, null, null);
        if (isEmpty(request)) {
            return problems.isEmpty() ? "Informe ao menos um dado novo da pessoa."
                    : "Cadastro não atualizado: " + String.join(" ", problems);
        }
        Conversation conversation = conversationRepository.findById(session.conversationId()).orElse(null);
        if (conversation == null) {
            return FAILURE;
        }
        String name = Optional.ofNullable(text(session.senderName())).orElse(DEFAULT_CONTACT_NAME);
        UUID contactId = AgentToolSupport.contactOf(session, conversation,
                AgentToolSupport.channelType(channelRepository, conversation), name, contacts, conversationRepository);
        if (contactId == null) {
            return FAILURE;
        }
        // A pessoa informa os próprios dados: mesmas regras do link de cadastro, sem permissão de usuário.
        inTenant(session.companyId(),
                () -> contactUseCase.updateFromRegistrationLink(session.companyId(), contactId, request));
        log.info("[AGENT][CONTACT] cadastro {} atualizado (company={}, conversation={})", contactId,
                session.companyId(), session.conversationId());
        String saved = "Cadastro atualizado.";
        return problems.isEmpty() ? saved + " Continue o atendimento normalmente."
                : saved + " Não gravado: " + String.join(" ", problems);
    }

    private static boolean isEmpty(UpdateContactRequest r) {
        return r.firstName() == null && r.lastName() == null && r.email() == null && r.birthDate() == null
                && r.zipCode() == null && r.street() == null && r.addressNumber() == null
                && r.addressComplement() == null && r.neighborhood() == null && r.city() == null && r.state() == null;
    }

    /** E-mail simples: um @, sem espaço, domínio com ponto. Inválido vira problema e fica de fora. */
    static String email(String raw, List<String> problems) {
        if (raw == null) {
            return null;
        }
        String s = raw.toLowerCase(Locale.ROOT);
        int at = s.indexOf('@');
        String domain = at < 0 ? "" : s.substring(at + 1);
        boolean valid = at > 0 && at == s.lastIndexOf('@') && s.length() <= MAX_EMAIL
                && s.chars().noneMatch(Character::isWhitespace)
                && domain.indexOf('.') > 0 && !domain.endsWith(".");
        if (!valid) {
            problems.add("o e-mail \"" + raw + "\" parece inválido; peça para a pessoa conferir.");
            return null;
        }
        return s;
    }

    /** Aceita dd/mm/aaaa ou aaaa-mm-dd; data futura ou inválida vira problema. */
    static LocalDate birthDate(String raw, List<String> problems) {
        if (raw == null) {
            return null;
        }
        try {
            LocalDate date = raw.contains("/") ? LocalDate.parse(raw, BR_DATE) : LocalDate.parse(raw);
            if (date.isAfter(LocalDate.now())) {
                problems.add("a data de nascimento está no futuro.");
                return null;
            }
            return date;
        } catch (DateTimeParseException e) {
            problems.add("a data de nascimento \"" + raw + "\" não está no formato dd/mm/aaaa.");
            return null;
        }
    }

    static String state(String raw, List<String> problems) {
        if (raw == null) {
            return null;
        }
        String s = raw.toUpperCase(Locale.ROOT);
        if (s.length() != 2 || !s.chars().allMatch(Character::isLetter)) {
            problems.add("a UF precisa ter 2 letras.");
            return null;
        }
        return s;
    }
}
