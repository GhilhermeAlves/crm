package com.becommerce.crm.communication.omnichannel.domain;

/**
 * Canal de comunicação pertencente a uma Company (ex.: WhatsApp).
 *
 * <p>Segurança: a credencial fica em {@link #encryptedCredentials}, cifrada com
 * o {@code TenantSecretCipher} (nunca em texto puro). {@link #secretsRef} é o
 * formato legado: o nome de uma variável de ambiente com o token. Configuração
 * operacional (não sensível) fica em {@link #config}.
 */
public class Channel {

    /** Prefixo de {@link #getCredentialRef()} quando a credencial está cifrada no banco. */
    public static final String ENCRYPTED_REF_PREFIX = "enc:";

    private final java.util.UUID id;
    private final java.util.UUID companyId;
    private final ChannelType type;
    private final ChannelProvider provider;
    private String name;
    private ChannelStatus status;
    private String externalId;
    private String config;
    private String secretsRef;
    /** Credencial cifrada ("v1:..."); tem prioridade sobre {@link #secretsRef}. */
    private String encryptedCredentials;
    /** Fluxo de atendimento escolhido para o canal. */
    private java.util.UUID botFlowId;
    /** Descarta mensagens de grupo (padrão). */
    private boolean ignoreGroups = true;
    private final java.time.LocalDateTime createdAt;
    private java.time.LocalDateTime updatedAt;

    private Channel(java.util.UUID id, java.util.UUID companyId, ChannelType type,
                    ChannelProvider provider, String name, ChannelStatus status,
                    String externalId, String config, String secretsRef,
                    java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
        this.id = id;
        this.companyId = companyId;
        this.type = type;
        this.provider = provider;
        this.name = name;
        this.status = status;
        this.externalId = externalId;
        this.config = config;
        this.secretsRef = secretsRef;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Channel create(java.util.UUID companyId, ChannelType type, ChannelProvider provider,
                                 String name, String externalId, String config, String secretsRef) {
        return new Channel(java.util.UUID.randomUUID(), companyId, type, provider, name,
                ChannelStatus.ACTIVE, externalId, config, secretsRef,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    public static Channel reconstitute(java.util.UUID id, java.util.UUID companyId, ChannelType type,
                                       ChannelProvider provider, String name, ChannelStatus status,
                                       String externalId, String config, String secretsRef,
                                       java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
        return new Channel(id, companyId, type, provider, name, status, externalId, config,
                secretsRef, createdAt, updatedAt);
    }

    public void update(String name, ChannelStatus status, String externalId, String config, String secretsRef) {
        this.name = name;
        this.status = status;
        this.externalId = externalId;
        this.config = config;
        this.secretsRef = secretsRef;
        this.updatedAt = java.time.LocalDateTime.now();
    }

    /** Grava a credencial já cifrada; {@code null} remove. */
    public void setEncryptedCredentials(String encryptedCredentials) {
        this.encryptedCredentials = encryptedCredentials;
    }

    public void setBotFlowId(java.util.UUID botFlowId) {
        this.botFlowId = botFlowId;
    }

    /**
     * Referência que os provedores recebem para achar a credencial: a cifrada
     * ({@value #ENCRYPTED_REF_PREFIX}...) ou, no legado, o nome da variável de ambiente.
     */
    public String getCredentialRef() {
        if (encryptedCredentials != null && !encryptedCredentials.isBlank()) {
            return ENCRYPTED_REF_PREFIX + encryptedCredentials;
        }
        return secretsRef;
    }

    public boolean hasCredentials() {
        return (encryptedCredentials != null && !encryptedCredentials.isBlank())
                || (secretsRef != null && !secretsRef.isBlank());
    }

    public void setIgnoreGroups(boolean ignoreGroups) {
        this.ignoreGroups = ignoreGroups;
    }

    public boolean isIgnoreGroups() { return ignoreGroups; }
    public java.util.UUID getId() { return id; }
    public java.util.UUID getCompanyId() { return companyId; }
    public ChannelType getType() { return type; }
    public ChannelProvider getProvider() { return provider; }
    public String getName() { return name; }
    public ChannelStatus getStatus() { return status; }
    public String getExternalId() { return externalId; }
    public String getConfig() { return config; }
    public String getSecretsRef() { return secretsRef; }
    public String getEncryptedCredentials() { return encryptedCredentials; }
    public java.util.UUID getBotFlowId() { return botFlowId; }
    public java.time.LocalDateTime getCreatedAt() { return createdAt; }
    public java.time.LocalDateTime getUpdatedAt() { return updatedAt; }
}
