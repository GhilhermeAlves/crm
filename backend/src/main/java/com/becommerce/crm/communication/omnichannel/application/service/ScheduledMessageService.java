package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ScheduleMessageRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.ScheduledMessageResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository.Scheduled;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository.Status;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Mensagens programadas para sair uma vez ou de tempos em tempos. */
@Service
public class ScheduledMessageService {

    static final int MAX_PER_CONVERSATION = 20;
    /** Depois disso (servidor parado), a mensagem perdeu a hora e não sai mais. */
    static final Duration TOLERANCE = Duration.ofHours(2);
    static final String LATE = "Passou da hora: o sistema estava fora do ar no horário programado.";

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ScheduledMessageRepository schedules;
    private final OmnichannelConversationRepository conversations;
    private final OmnichannelChannelRepository channels;
    private final OmnichannelMessageRepository messages;
    private final ConversationEventRepository events;
    private final MessageWindowPolicy windowPolicy;
    private final CompanyHolidays holidays;
    private final InboxRealtimePublisher realtime;

    public ScheduledMessageService(ScheduledMessageRepository schedules,
                                   OmnichannelConversationRepository conversations,
                                   OmnichannelChannelRepository channels, OmnichannelMessageRepository messages,
                                   ConversationEventRepository events, MessageWindowPolicy windowPolicy,
                                   CompanyHolidays holidays, InboxRealtimePublisher realtime) {
        this.schedules = schedules;
        this.conversations = conversations;
        this.channels = channels;
        this.messages = messages;
        this.events = events;
        this.windowPolicy = windowPolicy;
        this.holidays = holidays;
        this.realtime = realtime;
    }

    /** O que sobra fazer depois que a transação termina: enfileirar a mensagem ou avisar da falha. */
    public record Outcome(Message message, UUID conversationId, UUID notifyUserId, String failure) {
    }

    @Transactional(readOnly = true)
    public List<ScheduledMessageResponse> list(UUID companyId, UUID conversationId) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            return schedules.findVisible(companyId, conversationId).stream()
                    .map(ScheduledMessageService::toResponse).toList();
        });
    }

    @Transactional
    public ScheduledMessageResponse create(UUID companyId, UUID conversationId, ScheduleMessageRequest request,
                                           Actor actor) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            LocalDateTime now = LocalDateTime.now();
            if (!request.at().isAfter(now)) {
                throw new OmnichannelValidationException("Escolha um horário no futuro.");
            }
            if (request.at().isAfter(now.plusYears(1))) {
                throw new OmnichannelValidationException("Escolha uma data em até 1 ano.");
            }
            if (schedules.findVisible(companyId, conversationId).size() >= MAX_PER_CONVERSATION) {
                throw new OmnichannelConflictException("Esta conversa já tem " + MAX_PER_CONVERSATION
                        + " mensagens programadas. Remova alguma antes.");
            }
            SendSchedule schedule = new SendSchedule(request.at(), request.recurrence(), request.holidayRule());
            SendSchedule.Run first = schedule.next(0, now, holidays.of(companyId))
                    .orElseThrow(() -> new OmnichannelValidationException(
                            "Esta data é feriado e a regra escolhida é não enviar."));
            Scheduled saved = new Scheduled(UUID.randomUUID(), conversationId, request.body().trim(), schedule,
                    first.occurrence(), first.at(), Status.ACTIVE, null, actor.userId(), actor.name());
            schedules.insert(companyId, saved);
            record(companyId, conversationId, ConversationEventType.MESSAGE_SCHEDULED, actor, first.at().format(WHEN));
            return toResponse(saved);
        });
    }

    @Transactional
    public void cancel(UUID companyId, UUID conversationId, UUID id, Actor actor) {
        inTenant(companyId, () -> {
            Scheduled s = schedules.find(companyId, id)
                    .orElseThrow(() -> new OmnichannelNotFoundException(id, "Mensagem programada"));
            if (!schedules.cancel(companyId, conversationId, id)) {
                throw new OmnichannelNotFoundException(id, "Mensagem programada");
            }
            if (s.status() == Status.ACTIVE) {
                record(companyId, conversationId, ConversationEventType.SCHEDULE_CANCELED, actor,
                        s.nextRunAt().format(WHEN));
            }
            return null;
        });
    }

    /**
     * Passa a programação adiante e grava a mensagem na mesma transação: se dois processos
     * pegarem a mesma, só um grava, e nada se perde se o servidor cair no meio.
     */
    @Transactional
    public Optional<Outcome> run(UUID companyId, UUID id, LocalDateTime now) {
        return inTenant(companyId, () -> {
            Scheduled s = schedules.find(companyId, id).orElse(null);
            if (s == null || s.status() != Status.ACTIVE || s.nextRunAt().isAfter(now)) {
                return Optional.<Outcome>empty();
            }
            Conversation conversation = conversations.findById(s.conversationId()).orElseThrow();
            Channel channel = channels.findById(conversation.getChannelId()).orElseThrow();
            String failure = s.nextRunAt().isBefore(now.minus(TOLERANCE)) ? LATE
                    : windowPolicy.blocked(channel, conversation.getId()).orElse(null);
            SendSchedule.Run next = s.schedule().next(s.occurrence() + 1, now, holidays.of(companyId)).orElse(null);
            Status status = next != null ? Status.ACTIVE : failure != null ? Status.FAILED : Status.DONE;
            if (!schedules.advance(companyId, s, next, status, failure, now)) {
                return Optional.<Outcome>empty();
            }
            if (failure != null) {
                record(companyId, conversation.getId(), ConversationEventType.SCHEDULE_FAILED, null, failure);
                return Optional.of(new Outcome(null, conversation.getId(), s.createdBy(), failure));
            }
            // Um identificador por ocorrência: o banco recusa a mesma mensagem duas vezes.
            UUID clientMessageId = UUID.nameUUIDFromBytes(("scheduled:" + id + ":" + s.occurrence())
                    .getBytes(StandardCharsets.UTF_8));
            Message message = Message.createOutbound(companyId, conversation.getId(), channel.getId(),
                    channel.getExternalId(), conversation.getExternalPhone(), s.body(), clientMessageId);
            // Não é uma pessoa respondendo agora: não conta como resposta nem tira o assistente.
            message.markOrigin(MessageOrigin.FLOW, "Programada"
                    + (s.createdByName() == null ? "" : " por " + s.createdByName()));
            return Optional.of(new Outcome(messages.save(message), conversation.getId(), null, null));
        });
    }

    private void record(UUID companyId, UUID conversationId, ConversationEventType type, Actor actor, String detail) {
        events.append(companyId, conversationId, type, actor, detail);
        realtime.publish(companyId, conversationId, InboxRealtimePublisher.Change.CONVERSATION_UPDATED);
    }

    private void requireConversation(UUID companyId, UUID conversationId) {
        conversations.findById(conversationId).filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
    }

    private static ScheduledMessageResponse toResponse(Scheduled s) {
        return new ScheduledMessageResponse(s.id(), s.body(), s.schedule().recurrence(), s.schedule().holidayRule(),
                s.nextRunAt(), s.status() == Status.FAILED, s.lastError(), s.createdByName());
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
