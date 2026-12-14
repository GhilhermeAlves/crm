package com.becommerce.crm.communication.omnichannel.infrastructure;

import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.function.Function;

/**
 * Acha o token de um canal a partir de {@link Channel#getCredentialRef()}, nesta ordem:
 * <ol>
 *   <li>credencial cifrada no banco ({@code enc:v1:...});</li>
 *   <li>{@code secrets_ref} legado: nome de uma variável de ambiente;</li>
 *   <li>variável global do provedor (ex.: {@code META_WHATSAPP_ACCESS_TOKEN}) — fallback
 *       temporário, com WARN, até todos os canais terem o token cadastrado na tela Canais.</li>
 * </ol>
 * Nunca loga o valor do token.
 */
@Component
public class ChannelCredentialResolver {

    private static final Logger log = LoggerFactory.getLogger(ChannelCredentialResolver.class);

    private final TenantSecretCipher cipher;
    private final Function<String, String> env;

    @Autowired
    public ChannelCredentialResolver(TenantSecretCipher cipher) {
        this(cipher, System::getenv);
    }

    public ChannelCredentialResolver(TenantSecretCipher cipher, Function<String, String> env) {
        this.cipher = cipher;
        this.env = env;
    }

    /**
     * @param credentialRef  referência do canal (cifrada ou nome de variável)
     * @param legacyEnvName  variável global usada como último recurso
     * @param label          nome do provedor nas mensagens de erro
     */
    public String resolve(String credentialRef, String legacyEnvName, String label) {
        if (credentialRef != null && credentialRef.startsWith(Channel.ENCRYPTED_REF_PREFIX)) {
            if (cipher == null) {
                throw new OmnichannelProviderException("Credencial " + label + " cifrada sem chave mestra");
            }
            try {
                String value = cipher.decrypt(credentialRef.substring(Channel.ENCRYPTED_REF_PREFIX.length()));
                if (value != null && !value.isBlank()) {
                    return value;
                }
            } catch (TenantSecretCipher.SecretUnreadableException e) {
                throw new OmnichannelProviderException(
                        "Credencial " + label + " do canal não pôde ser lida; cadastre o token de novo em Canais");
            }
        } else if (credentialRef != null && !credentialRef.isBlank()) {
            String channelToken = env.apply(credentialRef);
            if (channelToken != null && !channelToken.isBlank()) {
                return channelToken;
            }
        }
        String token = env.apply(legacyEnvName);
        if (token == null || token.isBlank()) {
            throw new OmnichannelProviderException(
                    "Credencial " + label + " não configurada (" + legacyEnvName + ")");
        }
        log.warn("[CREDENCIAIS] canal {} sem token próprio; usando a variável global {} (legado). "
                + "Cadastre o token do canal na tela Conexões > Canais.", label, legacyEnvName);
        return token;
    }
}
