package com.becommerce.crm.communication.teamchat.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.PresenceState;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.service.MonitorService;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.teamchat.application.dto.CreateTeamChatRequest;
import com.becommerce.crm.communication.teamchat.application.dto.TeamChatResponse;
import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.application.dto.TeamPerson;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatNotifier;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository.Chat;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository.Member;
import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Chat interno da equipe. Toda operação exige participar da conversa; para os demais ela
 * responde como se não existisse, inclusive para administradores.
 */
@Service
public class TeamChatService {

    private static final int PAGE_SIZE = 50;
    private static final int MAX_MEMBERS = 100;

    private final TeamChatRepository chats;
    private final InboxAgentRepository team;
    private final MonitorService monitor;
    private final TeamChatNotifier notifier;

    public TeamChatService(TeamChatRepository chats, InboxAgentRepository team, MonitorService monitor,
                           TeamChatNotifier notifier) {
        this.chats = chats;
        this.team = team;
        this.monitor = monitor;
        this.notifier = notifier;
    }

    /** Pessoas ativas da empresa, menos quem pergunta. */
    @Transactional(readOnly = true)
    public List<TeamPerson> people(UUID companyId, UUID userId) {
        Map<UUID, PresenceState> presence = monitor.presence(companyId);
        return inTenant(companyId, () -> team.findActive(companyId).stream().filter(p -> !p.id().equals(userId))
                .map(p -> new TeamPerson(p.id(), p.name(), state(presence, p.id()))).toList());
    }

    @Transactional(readOnly = true)
    public List<TeamChatResponse> list(UUID companyId, UUID userId) {
        Map<UUID, PresenceState> presence = monitor.presence(companyId);
        return inTenant(companyId, () -> {
            List<Chat> found = chats.findByMember(companyId, userId);
            Map<UUID, List<Member>> members = chats.findMembers(companyId, found.stream().map(Chat::id).toList());
            return found.stream().map(c -> toResponse(c, members.getOrDefault(c.id(), List.of()), presence, userId))
                    .toList();
        });
    }

    /** Conversa direta repetida devolve a que já existe. */
    @Transactional
    public UUID create(UUID companyId, CreateTeamChatRequest request, Actor actor) {
        return inTenant(companyId, () -> {
            Set<UUID> others = new LinkedHashSet<>(request.userIds());
            others.remove(actor.userId());
            Set<UUID> everyone = new LinkedHashSet<>(others);
            everyone.add(actor.userId());
            requireActive(companyId, everyone);
            LocalDateTime now = LocalDateTime.now();
            UUID chatId;
            if (request.kind() == TeamChatKind.DIRECT) {
                if (others.size() != 1) {
                    throw new OmnichannelValidationException("Escolha uma pessoa para a conversa direta.");
                }
                chatId = chats.openDirect(companyId, actor.userId(), others.iterator().next(), now);
            } else {
                if (others.isEmpty()) {
                    throw new OmnichannelValidationException("Escolha pelo menos uma pessoa para o grupo.");
                }
                requireRoom(everyone.size());
                chatId = chats.createGroup(companyId, groupName(request.name()), actor.userId(), now);
                chats.addMembers(companyId, chatId, everyone, now);
            }
            notifier.changed(companyId, chatId, everyone);
            return chatId;
        });
    }

    @Transactional(readOnly = true)
    public List<TeamMessageResponse> messages(UUID companyId, UUID chatId, UUID userId, Long before) {
        return inTenant(companyId, () -> {
            requireMember(companyId, chatId, userId);
            return chats.findMessages(companyId, chatId, before, PAGE_SIZE);
        });
    }

    @Transactional
    public TeamMessageResponse send(UUID companyId, UUID chatId, String body, Actor actor) {
        return inTenant(companyId, () -> {
            requireMember(companyId, chatId, actor.userId());
            TeamMessageResponse message = chats.addMessage(companyId, chatId, actor.userId(), actor.name(),
                    body.trim(), LocalDateTime.now());
            // Quem responde já leu o que veio antes.
            chats.markRead(companyId, chatId, actor.userId(), message.seq());
            notifier.changed(companyId, chatId, memberIds(companyId, chatId));
            return message;
        });
    }

    @Transactional
    public void markRead(UUID companyId, UUID chatId, UUID userId, long upTo) {
        inTenant(companyId, () -> {
            requireMember(companyId, chatId, userId);
            chats.markRead(companyId, chatId, userId, upTo);
            return null;
        });
    }

    @Transactional
    public void rename(UUID companyId, UUID chatId, UUID userId, String name) {
        inTenant(companyId, () -> {
            requireGroup(companyId, chatId, userId);
            chats.rename(companyId, chatId, groupName(name));
            notifier.changed(companyId, chatId, memberIds(companyId, chatId));
            return null;
        });
    }

    /** Qualquer participante do grupo pode chamar mais gente. */
    @Transactional
    public void addMembers(UUID companyId, UUID chatId, UUID userId, Collection<UUID> added) {
        inTenant(companyId, () -> {
            requireGroup(companyId, chatId, userId);
            requireActive(companyId, added);
            Set<UUID> everyone = memberIds(companyId, chatId);
            everyone.addAll(added);
            requireRoom(everyone.size());
            chats.addMembers(companyId, chatId, added, LocalDateTime.now());
            notifier.changed(companyId, chatId, everyone);
            return null;
        });
    }

    /** Cada um pode sair; tirar outra pessoa é de quem criou o grupo. */
    @Transactional
    public void removeMember(UUID companyId, UUID chatId, UUID userId, UUID removed) {
        inTenant(companyId, () -> {
            Chat chat = requireGroup(companyId, chatId, userId);
            Set<UUID> before = memberIds(companyId, chatId);
            if (!removed.equals(userId) && !canRemove(chat, before, userId)) {
                throw new AccessDeniedException("Só quem criou o grupo pode tirar outras pessoas.");
            }
            chats.removeMember(companyId, chatId, removed);
            notifier.changed(companyId, chatId, before);
            return null;
        });
    }

    /**
     * Apaga a conversa para todos. A permissão (team-chat:delete) é conferida no controller;
     * aqui, só quem participa da conversa pode apagá-la.
     */
    @Transactional
    public void delete(UUID companyId, UUID chatId, UUID userId) {
        inTenant(companyId, () -> {
            requireMember(companyId, chatId, userId);
            Set<UUID> members = memberIds(companyId, chatId);
            chats.delete(companyId, chatId);
            notifier.changed(companyId, chatId, members);
            return null;
        });
    }

    /** Se quem criou já saiu do grupo, qualquer participante pode. */
    private static boolean canRemove(Chat chat, Set<UUID> members, UUID userId) {
        return chat.kind() == TeamChatKind.GROUP
                && (userId.equals(chat.createdBy()) || !members.contains(chat.createdBy()));
    }

    private Chat requireMember(UUID companyId, UUID chatId, UUID userId) {
        return chats.findForMember(companyId, chatId, userId)
                .orElseThrow(() -> new OmnichannelNotFoundException(chatId, "Chat"));
    }

    private Chat requireGroup(UUID companyId, UUID chatId, UUID userId) {
        Chat chat = requireMember(companyId, chatId, userId);
        if (chat.kind() != TeamChatKind.GROUP) {
            throw new OmnichannelConflictException("Só grupos podem ser alterados. Crie um grupo.");
        }
        return chat;
    }

    private void requireActive(UUID companyId, Collection<UUID> userIds) {
        Set<UUID> active = team.findActive(companyId).stream().map(AgentOption::id).collect(Collectors.toSet());
        if (!active.containsAll(userIds)) {
            throw new OmnichannelValidationException("Só pessoas ativas desta empresa podem participar.");
        }
    }

    private static void requireRoom(int size) {
        if (size > MAX_MEMBERS) {
            throw new OmnichannelValidationException("Um grupo pode ter até " + MAX_MEMBERS + " pessoas.");
        }
    }

    private static String groupName(String name) {
        if (name == null || name.isBlank()) {
            throw new OmnichannelValidationException("Dê um nome ao grupo.");
        }
        return name.trim();
    }

    private Set<UUID> memberIds(UUID companyId, UUID chatId) {
        return chats.findMembers(companyId, List.of(chatId)).getOrDefault(chatId, List.of()).stream()
                .map(Member::id).collect(Collectors.toCollection(HashSet::new));
    }

    private static TeamChatResponse toResponse(Chat c, List<Member> members, Map<UUID, PresenceState> presence,
                                               UUID userId) {
        String name = c.kind() == TeamChatKind.GROUP ? c.name() : members.stream()
                .filter(m -> !m.id().equals(userId)).map(Member::name).findFirst().orElse("Pessoa removida");
        Set<UUID> ids = members.stream().map(Member::id).collect(Collectors.toSet());
        return new TeamChatResponse(c.id(), c.kind(), name,
                members.stream().map(m -> new TeamPerson(m.id(), m.name(), state(presence, m.id()))).toList(),
                canRemove(c, ids, userId), c.lastMessage(), c.lastAuthorName(), c.lastMessageAt(), c.unread());
    }

    private static PresenceState state(Map<UUID, PresenceState> presence, UUID userId) {
        return presence.getOrDefault(userId, PresenceState.OFFLINE);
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
