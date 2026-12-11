package com.becommerce.crm.communication.omnichannel.domain;

/**
 * Conversa (thread) entre uma Company e um telefone externo, vinculada a um
 * canal. O {@code contactId} referencia a entidade de contato do CRM quando o
 * matching for bem-sucedido (sem duplicar o cadastro de contato).
 */
public class Conversation {

    private final java.util.UUID id;
    private final java.util.UUID companyId;
    private final java.util.UUID channelId;
    private java.util.UUID contactId;
    private final String externalPhone;
    private ConversationStatus status;
    private ConversationMode mode;
    private java.time.LocalDateTime humanUntil;
    private java.time.LocalDateTime lastMessageAt;
    private int unreadCount;
    private final java.time.LocalDateTime createdAt;
    private java.time.LocalDateTime updatedAt;
    private java.util.UUID assigneeId;
    private java.util.UUID queueId;
    private java.time.LocalDateTime waitingSince;
    private java.time.LocalDateTime firstResponseAt;
    private java.time.LocalDateTime snoozedUntil;
    private boolean group;

    private Conversation(java.util.UUID id, java.util.UUID companyId, java.util.UUID channelId,
                         java.util.UUID contactId, String externalPhone, ConversationStatus status,
                         ConversationMode mode, java.time.LocalDateTime lastMessageAt, int unreadCount,
                         java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
        this.id = id;
        this.companyId = companyId;
        this.channelId = channelId;
        this.contactId = contactId;
        this.externalPhone = externalPhone;
        this.status = status;
        this.mode = mode;
        this.lastMessageAt = lastMessageAt;
        this.unreadCount = unreadCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Conversation create(java.util.UUID companyId, java.util.UUID channelId,
                                      java.util.UUID contactId, String externalPhone) {
        return new Conversation(java.util.UUID.randomUUID(), companyId, channelId, contactId,
                externalPhone, ConversationStatus.OPEN, ConversationMode.AUTOMATIC, null, 0,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    /**
     * Conversa de grupo: fica sempre em modo humano (ver {@link #getMode()}) e
     * {@code externalPhone} guarda o id do grupo ({@code ...@g.us}), usado no envio.
     */
    public static Conversation createGroup(java.util.UUID companyId, java.util.UUID channelId, String groupId) {
        Conversation c = create(companyId, channelId, null, groupId);
        c.mode = ConversationMode.HUMAN;
        c.group = true;
        return c;
    }

    /**
     * Reconstitue uma conversa existente preservando o modo padrão
     * {@code AUTOMATIC} (compatibilidade com dados pré-V072).
     */
    public static Conversation reconstitute(java.util.UUID id, java.util.UUID companyId,
                                            java.util.UUID channelId, java.util.UUID contactId,
                                            String externalPhone, ConversationStatus status,
                                            java.time.LocalDateTime lastMessageAt, int unreadCount,
                                            java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
        return reconstitute(id, companyId, channelId, contactId, externalPhone, status,
                ConversationMode.AUTOMATIC, lastMessageAt, unreadCount, createdAt, updatedAt);
    }

    /** Reconstitue uma conversa existente com o modo de atendimento persistido. */
    public static Conversation reconstitute(java.util.UUID id, java.util.UUID companyId,
                                            java.util.UUID channelId, java.util.UUID contactId,
                                            String externalPhone, ConversationStatus status,
                                            ConversationMode mode, java.time.LocalDateTime lastMessageAt,
                                            int unreadCount, java.time.LocalDateTime createdAt,
                                            java.time.LocalDateTime updatedAt) {
        return new Conversation(id, companyId, channelId, contactId, externalPhone, status, mode,
                lastMessageAt, unreadCount, createdAt, updatedAt);
    }

    /** Restaura os campos do Inbox (usado só pelo repositório). */
    public void restoreInbox(java.util.UUID assigneeId, java.util.UUID queueId,
                             java.time.LocalDateTime waitingSince, java.time.LocalDateTime firstResponseAt,
                             java.time.LocalDateTime snoozedUntil, boolean group) {
        this.assigneeId = assigneeId;
        this.queueId = queueId;
        this.waitingSince = waitingSince;
        this.firstResponseAt = firstResponseAt;
        this.snoozedUntil = snoozedUntil;
        this.group = group;
    }

    /**
     * Um atendente aceita a conversa: vira dono dela e a IA fica suspensa.
     * Também reabre e tira do adiamento.
     */
    public void accept(java.util.UUID userId) {
        takeover();
        this.assigneeId = userId;
        this.status = ConversationStatus.OPEN;
        this.snoozedUntil = null;
    }

    /** Define o responsável sem mudar quem atende: o assistente, se estiver atendendo, continua. */
    public void assignTo(java.util.UUID userId) {
        this.assigneeId = userId;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Tira o responsável. Se a conversa estava com uma pessoa, ela volta para Aguardando. */
    public void unassign() {
        this.assigneeId = null;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Volta para Aguardando: aberta, sem responsável e sem o assistente. */
    public void setPending() {
        takeover();
        this.assigneeId = null;
        this.status = ConversationStatus.OPEN;
        this.snoozedUntil = null;
    }

    public void markUnread() {
        this.unreadCount = Math.max(1, unreadCount);
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Move a conversa para uma fila (setor); {@code null} = Geral. */
    public void moveToQueue(java.util.UUID queueId) {
        this.queueId = queueId;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Encerra o atendimento: vai para Resolvidos. */
    public void resolve() {
        this.status = ConversationStatus.CLOSED;
        this.snoozedUntil = null;
        this.waitingSince = null;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /**
     * Adia a conversa até {@code until}. Ela já sai sem dono e fora da IA, então
     * quando o prazo vence aparece em Pendentes sem depender de nenhum job.
     */
    public void snooze(java.time.LocalDateTime until) {
        takeover();
        this.assigneeId = null;
        this.status = ConversationStatus.OPEN;
        this.snoozedUntil = until;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public boolean isSnoozed() {
        return snoozedUntil != null && java.time.LocalDateTime.now().isBefore(snoozedUntil);
    }

    /** Um humano assume a conversa: a IA autônoma fica suspensa até {@link #releaseAutomation()}. */
    public void takeover() {
        this.mode = ConversationMode.HUMAN;
        this.humanUntil = null;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /**
     * Humano respondeu fora do CRM (ex.: celular do dono do número): suspende a
     * IA até {@code until}; depois disso a conversa volta sozinha ao automático.
     */
    public void pauseAutomationUntil(java.time.LocalDateTime until) {
        this.mode = ConversationMode.HUMAN;
        this.humanUntil = until;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Restabelece o atendimento automático (IA autônoma volta a poder responder). */
    public void releaseAutomation() {
        this.mode = ConversationMode.AUTOMATIC;
        this.humanUntil = null;
        this.assigneeId = null;
        this.snoozedUntil = null;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public boolean isInHumanMode() {
        return getMode() == ConversationMode.HUMAN;
    }

    /** Restaura o prazo persistido (usado só pelo repositório). */
    public void restoreHumanUntil(java.time.LocalDateTime humanUntil) {
        this.humanUntil = humanUntil;
    }

    private boolean pauseExpired() {
        return humanUntil != null && !java.time.LocalDateTime.now().isBefore(humanUntil);
    }

    public void touch(java.time.LocalDateTime at, boolean inbound) {
        this.lastMessageAt = at;
        if (inbound) {
            this.unreadCount++;
            if (this.waitingSince == null) {
                this.waitingSince = at;
            }
            // Contato voltou a escrever: a conversa resolvida ou adiada reabre.
            this.status = ConversationStatus.OPEN;
            this.snoozedUntil = null;
        } else {
            this.waitingSince = null;
            if (this.firstResponseAt == null) {
                this.firstResponseAt = at;
            }
        }
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public void markRead() {
        this.unreadCount = 0;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public void close() {
        this.status = ConversationStatus.CLOSED;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public void reopen() {
        this.status = ConversationStatus.OPEN;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public void assignContact(java.util.UUID contactId) {
        this.contactId = contactId;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    public java.util.UUID getId() { return id; }
    public java.util.UUID getCompanyId() { return companyId; }
    public java.util.UUID getChannelId() { return channelId; }
    public java.util.UUID getContactId() { return contactId; }
    public String getExternalPhone() { return externalPhone; }
    public ConversationStatus getStatus() { return status; }
    /**
     * Modo efetivo: uma pausa com prazo vencido já conta como AUTOMATIC. Grupo é sempre
     * HUMAN, o que barra IA e follow-ups em todas as guardas de modo.
     */
    public ConversationMode getMode() {
        if (group) {
            return ConversationMode.HUMAN;
        }
        return pauseExpired() ? ConversationMode.AUTOMATIC : mode;
    }
    /** Prazo da pausa ativa; {@code null} sem prazo ou já vencida. */
    public java.time.LocalDateTime getHumanUntil() { return group || pauseExpired() ? null : humanUntil; }
    public java.time.LocalDateTime getLastMessageAt() { return lastMessageAt; }
    public int getUnreadCount() { return unreadCount; }
    public java.time.LocalDateTime getCreatedAt() { return createdAt; }
    public java.time.LocalDateTime getUpdatedAt() { return updatedAt; }
    public java.util.UUID getAssigneeId() { return assigneeId; }
    public java.util.UUID getQueueId() { return queueId; }
    public java.time.LocalDateTime getWaitingSince() { return waitingSince; }
    public java.time.LocalDateTime getFirstResponseAt() { return firstResponseAt; }
    public java.time.LocalDateTime getSnoozedUntil() { return snoozedUntil; }
    public boolean isGroup() { return group; }
}
