package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.ChannelRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.ChannelResponse;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelChannelUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.EmailConnectionTester;
import com.becommerce.crm.communication.omnichannel.application.port.output.SystemMailAccount;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelCompanyResolver;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelChannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Gestão de canais omnichannel (Sprint 16). CRUD scoped à empresa ativa;
 * o isolamento por tenant é garantido pelo RLS FORCE (GUC) — não há filtro
 * adicional no serviço.
 */
@Service
public class OmnichannelChannelService implements OmnichannelChannelUseCase {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final OmnichannelChannelRepository channelRepository;
    private final OmnichannelCompanyResolver companyResolver;
    private final TenantSecretCipher cipher;
    private final FlowRepository flowRepository;
    private final EmailConnectionTester emailTester;
    private final SystemMailAccount systemMail;

    public OmnichannelChannelService(OmnichannelChannelRepository channelRepository,
                                     OmnichannelCompanyResolver companyResolver,
                                     TenantSecretCipher cipher,
                                     FlowRepository flowRepository,
                                     EmailConnectionTester emailTester,
                                     SystemMailAccount systemMail) {
        this.channelRepository = channelRepository;
        this.companyResolver = companyResolver;
        this.cipher = cipher;
        this.flowRepository = flowRepository;
        this.emailTester = emailTester;
        this.systemMail = systemMail;
    }

    @Override
    @Transactional
    public ChannelResponse create(UUID companyId, ChannelRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            ChannelRequest req = withEmailDefaults(request);
            requireExternalIdAvailable(req.externalId());
            Channel channel = Channel.create(companyId, req.type(), req.provider(),
                    req.name(), req.externalId(), req.config(), req.secretsRef());
            applyIgnoreGroups(channel, req);
            applyBotFlow(companyId, channel, req);
            EmailConnectionTester.EmailAccount tested = applyCredentials(channel, req, true);
            Channel saved = channelRepository.save(channel);
            syncSystemMail(companyId, saved, req, tested);
            return toResponse(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelResponse getById(UUID companyId, UUID channelId) {
        try {
            TenantContext.setCompanyId(companyId);
            return toResponse(requireOwned(companyId, channelId));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChannelResponse> listByCompany(UUID companyId) {
        try {
            TenantContext.setCompanyId(companyId);
            return channelRepository.findByCompanyId(companyId).stream()
                    .map(OmnichannelChannelService::toResponse).toList();
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public ChannelResponse update(UUID companyId, UUID channelId, ChannelRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            Channel channel = requireOwned(companyId, channelId);
            ChannelRequest req = withEmailDefaults(request);
            if (!Objects.equals(channel.getExternalId(), req.externalId())) {
                requireExternalIdAvailable(req.externalId());
            }
            ChannelStatus status = req.status() != null ? req.status() : channel.getStatus();
            channel.update(req.name(), status, req.externalId(), req.config(), req.secretsRef());
            applyIgnoreGroups(channel, req);
            applyBotFlow(companyId, channel, req);
            EmailConnectionTester.EmailAccount tested = applyCredentials(channel, req, false);
            Channel saved = channelRepository.save(channel);
            syncSystemMail(companyId, saved, req, tested);
            return toResponse(saved);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public ChannelResponse setStatus(UUID companyId, UUID channelId, ChannelStatus status) {
        try {
            TenantContext.setCompanyId(companyId);
            Channel channel = requireOwned(companyId, channelId);
            channel.update(channel.getName(), status, channel.getExternalId(),
                    channel.getConfig(), channel.getSecretsRef());
            return toResponse(channelRepository.save(channel));
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public void delete(UUID companyId, UUID channelId) {
        try {
            TenantContext.setCompanyId(companyId);
            Channel channel = requireOwned(companyId, channelId);
            if (channel.getType() == ChannelType.EMAIL) {
                systemMail.detachChannel(companyId, channelId);
            }
            channelRepository.delete(channel);
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * O webhook resolve a empresa só pelo external_id, então ele precisa ser
     * único no sistema todo. A consulta usa o resolver (SECURITY DEFINER) porque
     * o RLS esconde os canais das outras empresas.
     */
    private void requireExternalIdAvailable(String externalId) {
        if (externalId != null && !externalId.isBlank()
                && companyResolver.resolveCompanyByChannelReference(externalId).isPresent()) {
            throw new OmnichannelChannelConflictException(externalId);
        }
    }

    private Channel requireOwned(UUID companyId, UUID channelId) {
        Channel channel = channelRepository.findById(channelId)
                .orElseThrow(() -> new OmnichannelNotFoundException(channelId, "Canal"));
        if (!channel.getCompanyId().equals(companyId)) {
            throw new OmnichannelNotFoundException(channelId, "Canal");
        }
        return channel;
    }

    private static void applyIgnoreGroups(Channel channel, ChannelRequest request) {
        if (request.ignoreGroups() != null) {
            channel.setIgnoreGroups(request.ignoreGroups());
        }
    }

    /** Canal de e-mail: o endereço vira o externalId e o config guarda só dados não sensíveis. */
    private static ChannelRequest withEmailDefaults(ChannelRequest r) {
        if (r.type() != ChannelType.EMAIL) {
            if (r.email() != null) {
                throw new OmnichannelValidationException("Configuração de e-mail só vale para canais de e-mail.");
            }
            return r;
        }
        if (r.provider() != ChannelProvider.EMAIL_GMAIL && r.provider() != ChannelProvider.EMAIL_IMAP) {
            throw new OmnichannelValidationException("Canal de e-mail aceita Gmail ou IMAP/SMTP.");
        }
        if (r.email() == null) {
            throw new OmnichannelValidationException("Informe a conta de e-mail.");
        }
        String address = r.email().address().trim().toLowerCase();
        String config;
        try {
            config = JSON.writeValueAsString(java.util.Map.of("address", address,
                    "provider", r.provider().name()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        return new ChannelRequest(r.name(), r.type(), r.provider(), address, config, null, r.status(),
                r.ignoreGroups(), null, r.botFlowId(), r.email());
    }

    private void applyBotFlow(UUID companyId, Channel channel, ChannelRequest request) {
        UUID flowId = request.botFlowId();
        if (flowId != null && flowRepository.find(companyId, flowId).isEmpty()) {
            throw new OmnichannelNotFoundException(flowId, "Fluxo");
        }
        channel.setBotFlowId(flowId);
    }

    /**
     * Token (ou conta de e-mail) informado na tela: testa (e-mail), cifra e grava.
     * Vazio na edição mantém a credencial atual. Devolve a conta de e-mail testada.
     */
    private EmailConnectionTester.EmailAccount applyCredentials(Channel channel, ChannelRequest request,
                                                                boolean creating) {
        if (request.type() == ChannelType.EMAIL) {
            ChannelRequest.EmailSettings e = request.email();
            boolean hasPassword = e.password() != null && !e.password().isBlank();
            if (!hasPassword) {
                if (creating || channel.getEncryptedCredentials() == null) {
                    throw new OmnichannelValidationException("Informe a senha da conta de e-mail.");
                }
                return null;
            }
            EmailConnectionTester.EmailAccount account = resolveEmailAccount(request.provider(), e);
            String problem = emailTester.test(account);
            if (problem != null) {
                throw new OmnichannelValidationException(problem);
            }
            channel.setEncryptedCredentials(cipher.encrypt(toJson(account)));
            return account;
        }
        String token = request.credentials();
        if (token != null && !token.isBlank()) {
            channel.setEncryptedCredentials(cipher.encrypt(token.trim()));
        }
        return null;
    }

    /**
     * O e-mail conectado em Canais também envia convites e formulários. Passa a enviar
     * quando a empresa pede ("Usar para enviar") ou quando ainda não tem conta de envio;
     * o canal que já envia acompanha a troca de senha.
     */
    private void syncSystemMail(UUID companyId, Channel channel, ChannelRequest request,
                                EmailConnectionTester.EmailAccount tested) {
        if (request.type() != ChannelType.EMAIL) {
            return;
        }
        boolean asked = Boolean.TRUE.equals(request.email().useForSystemMail());
        Optional<UUID> source = systemMail.sourceChannel(companyId);
        boolean isSource = source.map(channel.getId()::equals).orElse(false);
        boolean first = source.isEmpty() && !systemMail.isConfigured(companyId);
        if (!asked && !first && !(isSource && tested != null)) {
            return;
        }
        EmailConnectionTester.EmailAccount account = tested != null ? tested : storedAccount(channel);
        systemMail.useChannel(companyId, channel.getId(), account.address(), account.smtpHost(),
                account.smtpPort(), account.password());
    }

    /** Conta de e-mail guardada (cifrada) no canal. */
    private EmailConnectionTester.EmailAccount storedAccount(Channel channel) {
        try {
            JsonNode n = JSON.readTree(cipher.decrypt(channel.getEncryptedCredentials()));
            return new EmailConnectionTester.EmailAccount(n.path("address").asText(), n.path("username").asText(),
                    n.path("password").asText(), n.path("imapHost").asText(), n.path("imapPort").asInt(),
                    n.path("smtpHost").asText(), n.path("smtpPort").asInt(), n.path("smtpSsl").asBoolean());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Conta de e-mail do canal ilegível.", e);
        }
    }

    static EmailConnectionTester.EmailAccount resolveEmailAccount(ChannelProvider provider,
                                                                 ChannelRequest.EmailSettings e) {
        String address = e.address().trim().toLowerCase();
        String username = e.username() == null || e.username().isBlank() ? address : e.username().trim();
        String password = e.password().replace(" ", "");
        if (provider == ChannelProvider.EMAIL_GMAIL) {
            return new EmailConnectionTester.EmailAccount(address, username, password,
                    "imap.gmail.com", 993, "smtp.gmail.com", 465, true);
        }
        if (isBlank(e.imapHost()) || isBlank(e.smtpHost())) {
            throw new OmnichannelValidationException("Informe os servidores IMAP e SMTP.");
        }
        int imapPort = e.imapPort() != null ? e.imapPort() : 993;
        int smtpPort = e.smtpPort() != null ? e.smtpPort() : 587;
        if (imapPort < 1 || imapPort > 65535 || smtpPort < 1 || smtpPort > 65535) {
            throw new OmnichannelValidationException("Porta inválida.");
        }
        boolean ssl = e.smtpSsl() != null ? e.smtpSsl() : smtpPort == 465;
        // A senha do IMAP/SMTP personalizado pode ter espaços: usa o valor como veio.
        return new EmailConnectionTester.EmailAccount(address, username, e.password(),
                e.imapHost().trim(), imapPort, e.smtpHost().trim(), smtpPort, ssl);
    }

    private static String toJson(EmailConnectionTester.EmailAccount a) {
        try {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("address", a.address());
            m.put("username", a.username());
            m.put("password", a.password());
            m.put("imapHost", a.imapHost());
            m.put("imapPort", a.imapPort());
            m.put("smtpHost", a.smtpHost());
            m.put("smtpPort", a.smtpPort());
            m.put("smtpSsl", a.smtpSsl());
            return JSON.writeValueAsString(m);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static ChannelResponse toResponse(Channel c) {
        return new ChannelResponse(c.getId(), c.getCompanyId(), c.getType(), c.getProvider(),
                c.getName(), c.getStatus(), c.getExternalId(), c.getConfig(), c.getSecretsRef(),
                c.getCreatedAt(), c.getUpdatedAt(), c.isIgnoreGroups(), c.hasCredentials(),
                c.getEncryptedCredentials() != null, c.getBotFlowId());
    }
}
