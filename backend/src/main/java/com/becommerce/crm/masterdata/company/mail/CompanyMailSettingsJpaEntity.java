package com.becommerce.crm.masterdata.company.mail;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Conta de e-mail (SMTP) da clínica para enviar formulários (V116). */
@Entity
@Table(name = "company_mail_settings")
public class CompanyMailSettingsJpaEntity {

    @Id
    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "email")
    private String email;

    @Column(name = "sender_name")
    private String senderName;

    @Column(name = "host")
    private String host;

    @Column(name = "port")
    private int port;

    @Column(name = "password_cipher")
    private String passwordCipher;

    @Column(name = "invite_enabled")
    private boolean inviteEnabled;

    @Column(name = "invite_logo")
    private String inviteLogo;

    @Column(name = "invite_color")
    private String inviteColor;

    @Column(name = "invite_title")
    private String inviteTitle;

    @Column(name = "invite_message")
    private String inviteMessage;

    @Column(name = "invite_footer")
    private String inviteFooter;

    /** Canal de e-mail de onde a conta veio (V212); nulo = cadastrada na página antiga. */
    @Column(name = "source_channel_id")
    private UUID sourceChannelId;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    protected CompanyMailSettingsJpaEntity() {
    }

    public CompanyMailSettingsJpaEntity(UUID companyId) {
        this.companyId = companyId;
    }

    public void update(String email, String senderName, String host, int port, String passwordCipher,
                       UUID updatedBy) {
        this.email = email;
        this.senderName = senderName;
        this.host = host;
        this.port = port;
        if (passwordCipher != null) {
            this.passwordCipher = passwordCipher;
        }
        this.updatedBy = updatedBy;
        this.updatedAt = LocalDateTime.now();
    }

    /** Conta do canal de e-mail conectado em Canais; o nome do remetente e o modelo ficam. */
    public void useChannel(UUID channelId, String email, String host, int port, String passwordCipher) {
        this.sourceChannelId = channelId;
        this.email = email;
        this.host = host;
        this.port = port;
        this.passwordCipher = passwordCipher;
        this.updatedAt = LocalDateTime.now();
    }

    public void detachChannel() {
        this.sourceChannelId = null;
        this.updatedAt = LocalDateTime.now();
    }

    /** Modelo do e-mail de convite (V127). */
    public void updateInviteTemplate(boolean enabled, String logo, String color, String title, String message,
                                     String footer, UUID updatedBy) {
        this.inviteEnabled = enabled;
        this.inviteLogo = logo;
        this.inviteColor = color;
        this.inviteTitle = title;
        this.inviteMessage = message;
        this.inviteFooter = footer;
        this.updatedBy = updatedBy;
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getCompanyId() { return companyId; }
    public String getEmail() { return email; }
    public String getSenderName() { return senderName; }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getPasswordCipher() { return passwordCipher; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public UUID getSourceChannelId() { return sourceChannelId; }
    public boolean isInviteEnabled() { return inviteEnabled; }
    public String getInviteLogo() { return inviteLogo; }
    public String getInviteColor() { return inviteColor; }
    public String getInviteTitle() { return inviteTitle; }
    public String getInviteMessage() { return inviteMessage; }
    public String getInviteFooter() { return inviteFooter; }
}
