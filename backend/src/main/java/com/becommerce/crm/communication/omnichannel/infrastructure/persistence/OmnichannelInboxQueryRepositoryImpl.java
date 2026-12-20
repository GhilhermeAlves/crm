package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationSla;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageHit;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxQueryRepository;
import com.becommerce.crm.communication.omnichannel.application.service.MessageSearchText;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.shared.application.dto.PageResponse;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Consultas do Inbox em SQL nativo (RLS aplicado pela conexão do tenant). */
@Repository
public class OmnichannelInboxQueryRepositoryImpl implements OmnichannelInboxQueryRepository {

    /** Modo efetivo: pausa humana com prazo vencido já conta como IA. */
    static final String HUMAN =
            "(c.handoff_mode = 'HUMAN' AND (c.human_until IS NULL OR c.human_until > :now))";
    static final String OPEN = "(c.status = 'OPEN')";
    static final String SNOOZED = "(c.snoozed_until IS NOT NULL AND c.snoozed_until > :now)";

    static final Map<InboxTab, String> TAB_PREDICATES = Map.of(
            InboxTab.RESOLVED, "c.status = 'CLOSED'",
            InboxTab.SNOOZED, OPEN + " AND " + SNOOZED,
            InboxTab.AI, OPEN + " AND NOT " + SNOOZED + " AND NOT " + HUMAN,
            InboxTab.PENDING, OPEN + " AND NOT " + SNOOZED + " AND " + HUMAN + " AND c.assignee_id IS NULL",
            InboxTab.MINE, OPEN + " AND NOT " + SNOOZED + " AND " + HUMAN + " AND c.assignee_id = :userId",
            InboxTab.ALL, "TRUE");

    static final String FROM = """
            FROM omnichannel_conversations c
            JOIN omnichannel_channels ch ON ch.id = c.channel_id
            LEFT JOIN contacts ct ON ct.id = c.contact_id AND ct.deleted_at IS NULL
            LEFT JOIN users u ON u.id = c.assignee_id
            LEFT JOIN omnichannel_queues q ON q.id = c.queue_id
            LEFT JOIN omnichannel_tickets tk ON tk.conversation_id = c.id AND tk.closed_at IS NULL
            WHERE c.company_id = :companyId
              AND NOT EXISTS (SELECT 1 FROM omnichannel_ignored_contacts ig
                               WHERE ig.company_id = c.company_id
                                 AND ig.phone = regexp_replace(c.external_phone, '\\D', '', 'g'))
            """;

    /** Canais com janela de 24h; ver {@link MessageWindow#appliesTo}. */
    static final String WINDOWED = "ch.provider IN ('META_CLOUD', 'META_INSTAGRAM')";
    static final String LAST_INBOUND = "(SELECT MAX(li.created_at) FROM omnichannel_messages li"
            + " WHERE li.conversation_id = c.id AND li.direction = 'INBOUND')";

    /** Fixada por quem consulta; fora da lista do atendente (painel, detalhe) vale falso. */
    static final String PINNED = "EXISTS (SELECT 1 FROM omnichannel_pinned_conversations pin"
            + " WHERE pin.conversation_id = c.id AND pin.user_id = CAST(:userId AS uuid))";

    /**
     * Agente que atende agora, na ordem do AgentRoutingService: o da conversa (handoff),
     * o do número (só LIGADO) e o padrão da empresa (só LIGADO).
     */
    static final String AGENT_NAME = """
            COALESCE(
                (SELECT ap.name FROM agent_profiles ap WHERE ap.id = c.agent_profile_id AND ap.is_active),
                (SELECT ap.name FROM agent_profiles ap
                  WHERE ap.id = ch.agent_profile_id AND ap.is_active AND ap.status = 'LIGADO'),
                (SELECT ap.name FROM agent_profiles ap
                  WHERE ap.company_id = c.company_id AND ap.is_default AND ap.is_active AND ap.status = 'LIGADO'
                  LIMIT 1))""";

    static final String SELECT = select("FALSE");
    static final String LIST_SELECT = select(PINNED);

    private static String select(String pinned) {
        return """
            SELECT c.id, c.channel_id, c.contact_id, c.external_phone, c.status,
                   CASE WHEN %s THEN 'HUMAN' ELSE 'AUTOMATIC' END AS mode,
                   c.last_message_at, c.unread_count, c.created_at,
                   (SELECT m.body FROM omnichannel_messages m
                     WHERE m.conversation_id = c.id ORDER BY m.created_at DESC LIMIT 1) AS last_message,
                   (SELECT m.direction || ':' || m.status FROM omnichannel_messages m
                     WHERE m.conversation_id = c.id ORDER BY m.created_at DESC LIMIT 1) AS last_message_state,
                   %s AS pinned,
                   NULLIF(TRIM(CONCAT_WS(' ', ct.first_name, ct.last_name)), '') AS contact_name,
                   ct.avatar_url AS contact_avatar_url,
                   ch.name AS channel_name, c.queue_id, q.name AS queue_name, c.assignee_id,
                   NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), '') AS assignee_name,
                   c.waiting_since, c.first_response_at, c.snoozed_until, c.is_group,
                   tk.first_responded_at, tk.first_attention_at, tk.first_critical_at,
                   tk.resolution_attention_at, tk.resolution_critical_at, tk.sla_paused_since,
                   ch.provider, CASE WHEN %s THEN %s END AS last_inbound_at,
                   %s AS agent_name
            """.formatted(HUMAN, pinned, WINDOWED, LAST_INBOUND, AGENT_NAME);
    }

    static final RowMapper<ConversationResponse> MAPPER = OmnichannelInboxQueryRepositoryImpl::map;

    private final NamedParameterJdbcTemplate jdbc;

    public OmnichannelInboxQueryRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public PageResponse<ConversationResponse> search(UUID companyId, UUID userId, InboxFilter filter,
                                                     LocalDateTime now, int page, int pageSize) {
        MapSqlParameterSource params = params(companyId, userId, now);
        StringBuilder where = new StringBuilder(FROM).append(filterSql(filter, params));
        if (filter.tab() != null) {
            where.append(" AND ").append(TAB_PREDICATES.get(filter.tab()));
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + where, params, Long.class);
        params.addValue("limit", pageSize).addValue("offset", (long) page * pageSize);
        String order = filter.oldestFirst()
                ? " ORDER BY pinned DESC, c.last_message_at ASC NULLS LAST, c.id"
                : " ORDER BY pinned DESC, c.last_message_at DESC NULLS LAST, c.id";
        List<ConversationResponse> rows = jdbc.query(
                LIST_SELECT + where + order + " LIMIT :limit OFFSET :offset", params, MAPPER);
        return PageResponse.of(rows, page, pageSize, total == null ? 0 : total);
    }

    @Override
    public Map<InboxTab, Long> countByTab(UUID companyId, UUID userId, InboxFilter filter, LocalDateTime now) {
        MapSqlParameterSource params = params(companyId, userId, now);
        StringBuilder sql = new StringBuilder("SELECT ");
        InboxTab[] tabs = InboxTab.values();
        for (int i = 0; i < tabs.length; i++) {
            if (i > 0) sql.append(", ");
            sql.append("COUNT(*) FILTER (WHERE ").append(TAB_PREDICATES.get(tabs[i])).append(") AS ")
                    .append(tabs[i].name().toLowerCase());
        }
        sql.append(' ').append(FROM).append(filterSql(filter, params));
        return jdbc.queryForObject(sql.toString(), params, (rs, n) -> {
            Map<InboxTab, Long> counts = new EnumMap<>(InboxTab.class);
            for (InboxTab tab : tabs) {
                counts.put(tab, rs.getLong(tab.name().toLowerCase()));
            }
            return counts;
        });
    }

    @Override
    public List<MessageSearchResult> searchMessages(UUID companyId, UUID conversationId, String text, int limit) {
        // A posição é calculada antes do filtro, na mesma ordem da paginação do chat.
        String sql = """
                SELECT t.id, t.created_at, t.position
                  FROM (SELECT m.id, m.created_at, m.body,
                               ROW_NUMBER() OVER (ORDER BY m.created_at DESC) - 1 AS position
                          FROM omnichannel_messages m
                         WHERE m.company_id = :companyId AND m.conversation_id = :conversationId) t
                 WHERE t.body ILIKE :text
                 ORDER BY t.position
                 LIMIT :limit
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("conversationId", conversationId)
                .addValue("text", "%" + escapeLike(text) + "%")
                .addValue("limit", limit);
        return jdbc.query(sql, params, (rs, n) -> new MessageSearchResult(rs.getObject("id", UUID.class),
                toLocal(rs.getTimestamp("created_at")), rs.getLong("position")));
    }

    @Override
    public Optional<ConversationResponse> findById(UUID companyId, UUID conversationId, LocalDateTime now) {
        MapSqlParameterSource params = params(companyId, null, now).addValue("id", conversationId);
        // Sem o filtro de ignorados: o detalhe de uma conversa aberta continua acessível.
        String sql = SELECT + """
                FROM omnichannel_conversations c
                JOIN omnichannel_channels ch ON ch.id = c.channel_id
                LEFT JOIN contacts ct ON ct.id = c.contact_id AND ct.deleted_at IS NULL
                LEFT JOIN users u ON u.id = c.assignee_id
                LEFT JOIN omnichannel_queues q ON q.id = c.queue_id
                LEFT JOIN omnichannel_tickets tk ON tk.conversation_id = c.id AND tk.closed_at IS NULL
                WHERE c.company_id = :companyId AND c.id = :id
                """;
        return jdbc.query(sql, params, MAPPER).stream().findFirst();
    }

    private static MapSqlParameterSource params(UUID companyId, UUID userId, LocalDateTime now) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("userId", userId)
                .addValue("now", Timestamp.valueOf(now));
    }

    private static String filterSql(InboxFilter filter, MapSqlParameterSource params) {
        StringBuilder sql = new StringBuilder();
        if (filter.channelId() != null) {
            sql.append(" AND c.channel_id = :channelId");
            params.addValue("channelId", filter.channelId());
        }
        if (filter.channelType() != null) {
            sql.append(" AND ch.type = :channelType");
            params.addValue("channelType", filter.channelType().name());
        }
        if (filter.queueId() != null) {
            sql.append(" AND c.queue_id = :queueId");
            params.addValue("queueId", filter.queueId());
        }
        if (filter.assigneeId() != null) {
            sql.append(" AND c.assignee_id = :assigneeId");
            params.addValue("assigneeId", filter.assigneeId());
        }
        if (filter.group() != null) {
            sql.append(" AND c.is_group = :isGroup");
            params.addValue("isGroup", filter.group());
        }
        if (filter.unreadOnly()) {
            sql.append(" AND c.unread_count > 0");
        }
        if (filter.tagId() != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM contact_tags ctg"
                    + " WHERE ctg.contact_id = c.contact_id AND ctg.tag_id = :tagId)");
            params.addValue("tagId", filter.tagId());
        }
        if (filter.window() != null) {
            LocalDateTime now = ((Timestamp) params.getValue("now")).toLocalDateTime();
            params.addValue("windowStart", Timestamp.valueOf(now.minus(MessageWindow.LENGTH)))
                    .addValue("closingStart", Timestamp.valueOf(
                            now.minus(MessageWindow.LENGTH).plus(MessageWindow.CLOSING)));
            String window = switch (filter.window()) {
                case OPEN -> " AND " + LAST_INBOUND + " > :windowStart";
                case CLOSING -> " AND " + LAST_INBOUND + " > :windowStart AND " + LAST_INBOUND + " <= :closingStart";
                case CLOSED -> " AND COALESCE(" + LAST_INBOUND + " <= :windowStart, TRUE)";
            };
            sql.append(" AND ").append(WINDOWED).append(window);
        }
        period(sql, params, "c.last_message_at", filter.lastFrom(), filter.lastTo());
        String q = filter.q() == null ? "" : filter.q().trim();
        if (!q.isEmpty()) {
            String digits = q.replaceAll("\\D", "");
            sql.append(" AND (CONCAT_WS(' ', ct.first_name, ct.last_name) ILIKE :qName");
            params.addValue("qName", "%" + escapeLike(q) + "%");
            if (!digits.isEmpty()) {
                sql.append(" OR regexp_replace(c.external_phone, '\\D', '', 'g') LIKE :qDigits");
                params.addValue("qDigits", "%" + digits + "%");
            }
            sql.append(')');
        }
        return sql.toString();
    }

    /** Dias inteiros, com os dois extremos incluídos. */
    private static void period(StringBuilder sql, MapSqlParameterSource params, String column,
                               LocalDate from, LocalDate to) {
        if (from != null) {
            sql.append(" AND ").append(column).append(" >= :periodFrom");
            params.addValue("periodFrom", Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sql.append(" AND ").append(column).append(" < :periodTo");
            params.addValue("periodTo", Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
    }

    @Override
    public PageResponse<InboxMessageHit> searchAllMessages(UUID companyId, UUID userId, InboxMessageQuery query,
                                                           MessageSearchText text, LocalDateTime now,
                                                           int page, int pageSize) {
        MapSqlParameterSource params = params(companyId, userId, now);
        InboxFilter scope = new InboxFilter(null, null, null, query.channelType(), query.queueId(), false,
                query.assigneeId(), null, false, null, null, null, null);
        StringBuilder where = new StringBuilder(
                FROM.replaceFirst("WHERE", "JOIN omnichannel_messages hit ON hit.conversation_id = c.id\nWHERE"))
                .append(" AND hit.company_id = :companyId").append(filterSql(scope, params));
        if (!query.seeAll()) {
            where.append(" AND (c.assignee_id = :userId OR c.assignee_id IS NULL)");
        }
        period(where, params, "hit.created_at", query.from(), query.to());
        textSql(where, params, text);

        Long total = jdbc.queryForObject("SELECT COUNT(*) " + where, params, Long.class);
        params.addValue("limit", pageSize).addValue("offset", (long) page * pageSize);
        List<InboxMessageHit> rows = jdbc.query(SELECT + """
                , hit.id AS hit_id, hit.body AS hit_body, hit.direction AS hit_direction,
                  hit.created_at AS hit_created_at,
                  (SELECT COUNT(*) FROM omnichannel_messages newer
                    WHERE newer.conversation_id = c.id AND newer.created_at > hit.created_at) AS hit_position
                """ + where + " ORDER BY hit.created_at DESC, hit.id LIMIT :limit OFFSET :offset", params,
                (rs, n) -> new InboxMessageHit(rs.getObject("hit_id", UUID.class), rs.getString("hit_body"),
                        MessageDirection.valueOf(rs.getString("hit_direction")),
                        toLocal(rs.getTimestamp("hit_created_at")), rs.getLong("hit_position"), map(rs, n)));
        return PageResponse.of(rows, page, pageSize, total == null ? 0 : total);
    }

    private static final String HIT_VECTOR = "to_tsvector('portuguese', app.fold_text(hit.body))";

    /**
     * Palavras: todas, pelo índice de texto. Palavras que o dicionário ignora ("de", "não")
     * não formam consulta; nesse caso, e nas frases exatas, compara o próprio texto.
     */
    private void textSql(StringBuilder sql, MapSqlParameterSource params, MessageSearchText text) {
        if (!text.words().isEmpty()) {
            params.addValue("words", text.words());
            Integer nodes = jdbc.queryForObject(
                    "SELECT numnode(plainto_tsquery('portuguese', app.fold_text(:words)))", params, Integer.class);
            if (nodes != null && nodes > 0) {
                sql.append(" AND ").append(HIT_VECTOR)
                        .append(" @@ plainto_tsquery('portuguese', app.fold_text(:words))");
            } else {
                params.addValue("wordsLike", "%" + escapeLike(text.words()) + "%");
                sql.append(" AND app.fold_text(hit.body) LIKE app.fold_text(:wordsLike)");
            }
        }
        for (int i = 0; i < text.phrases().size(); i++) {
            params.addValue("phrase" + i, "%" + escapeLike(text.phrases().get(i)) + "%");
            sql.append(" AND app.fold_text(hit.body) LIKE app.fold_text(:phrase").append(i).append(')');
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static ConversationResponse map(ResultSet rs, int rowNum) throws SQLException {
        return new ConversationResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("channel_id", UUID.class),
                rs.getObject("contact_id", UUID.class),
                rs.getString("external_phone"),
                ConversationStatus.valueOf(rs.getString("status")),
                ConversationMode.valueOf(rs.getString("mode")),
                toLocal(rs.getTimestamp("last_message_at")),
                rs.getString("last_message"),
                rs.getInt("unread_count"),
                toLocal(rs.getTimestamp("created_at")),
                rs.getString("contact_name"),
                rs.getString("contact_avatar_url"),
                rs.getString("channel_name"),
                rs.getObject("queue_id", UUID.class),
                rs.getString("queue_name"),
                rs.getObject("assignee_id", UUID.class),
                rs.getString("assignee_name"),
                toLocal(rs.getTimestamp("waiting_since")),
                toLocal(rs.getTimestamp("first_response_at")),
                toLocal(rs.getTimestamp("snoozed_until")),
                rs.getBoolean("is_group"),
                sla(rs), MessageWindow.appliesTo(ChannelProvider.valueOf(rs.getString("provider")))
                        ? MessageWindow.since(toLocal(rs.getTimestamp("last_inbound_at"))) : null,
                part(rs.getString("last_message_state"), 0), part(rs.getString("last_message_state"), 1),
                rs.getBoolean("pinned"), rs.getString("agent_name"));
    }

    /** "OUTBOUND:READ" → direção (0) ou situação (1). */
    private static String part(String state, int index) {
        if (state == null) return null;
        String[] parts = state.split(":", 2);
        return parts.length > index ? parts[index] : null;
    }

    /** {@code null} quando a conversa não tem prazo. */
    private static ConversationSla sla(ResultSet rs) throws SQLException {
        LocalDateTime firstCritical = toLocal(rs.getTimestamp("first_critical_at"));
        LocalDateTime resolutionCritical = toLocal(rs.getTimestamp("resolution_critical_at"));
        if (firstCritical == null && resolutionCritical == null) {
            return null;
        }
        return new ConversationSla(toLocal(rs.getTimestamp("first_responded_at")),
                toLocal(rs.getTimestamp("first_attention_at")), firstCritical,
                toLocal(rs.getTimestamp("resolution_attention_at")), resolutionCritical,
                rs.getTimestamp("sla_paused_since") != null);
    }

    private static LocalDateTime toLocal(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
