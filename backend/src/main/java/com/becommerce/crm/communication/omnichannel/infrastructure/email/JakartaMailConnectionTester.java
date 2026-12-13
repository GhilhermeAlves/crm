package com.becommerce.crm.communication.omnichannel.infrastructure.email;

import com.becommerce.crm.communication.omnichannel.application.port.output.EmailConnectionTester;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.Transport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Properties;

/** Faz login IMAP (SSL) e SMTP (SSL ou STARTTLS) com tempo limite curto. Não lê nem envia nada. */
@Component
public class JakartaMailConnectionTester implements EmailConnectionTester {

    private static final Logger log = LoggerFactory.getLogger(JakartaMailConnectionTester.class);
    private static final String TIMEOUT_MS = "10000";

    @Override
    public String test(EmailAccount account) {
        try {
            testImap(account);
        } catch (AuthenticationFailedException e) {
            return "Login IMAP recusado. Confira o usuário e a senha (no Gmail, use uma senha de app).";
        } catch (MessagingException e) {
            log.info("Teste IMAP falhou ({}): {}", account.imapHost(), e.getMessage());
            return "Não foi possível conectar ao IMAP " + account.imapHost() + ":" + account.imapPort() + ".";
        }
        try {
            testSmtp(account);
        } catch (AuthenticationFailedException e) {
            return "Login SMTP recusado. Confira o usuário e a senha.";
        } catch (MessagingException e) {
            log.info("Teste SMTP falhou ({}): {}", account.smtpHost(), e.getMessage());
            return "Não foi possível conectar ao SMTP " + account.smtpHost() + ":" + account.smtpPort() + ".";
        }
        return null;
    }

    private static void testImap(EmailAccount a) throws MessagingException {
        Properties p = new Properties();
        p.put("mail.store.protocol", "imaps");
        p.put("mail.imaps.connectiontimeout", TIMEOUT_MS);
        p.put("mail.imaps.timeout", TIMEOUT_MS);
        p.put("mail.imaps.ssl.checkserveridentity", "true");
        Store store = Session.getInstance(p).getStore("imaps");
        try {
            store.connect(a.imapHost(), a.imapPort(), a.username(), a.password());
        } finally {
            if (store.isConnected()) {
                store.close();
            }
        }
    }

    private static void testSmtp(EmailAccount a) throws MessagingException {
        String protocol = a.smtpSsl() ? "smtps" : "smtp";
        Properties p = new Properties();
        p.put("mail." + protocol + ".auth", "true");
        p.put("mail." + protocol + ".connectiontimeout", TIMEOUT_MS);
        p.put("mail." + protocol + ".timeout", TIMEOUT_MS);
        if (a.smtpSsl()) {
            p.put("mail.smtps.ssl.checkserveridentity", "true");
        } else {
            p.put("mail.smtp.starttls.enable", "true");
            p.put("mail.smtp.starttls.required", "true");
        }
        Transport transport = Session.getInstance(p).getTransport(protocol);
        try {
            transport.connect(a.smtpHost(), a.smtpPort(), a.username(), a.password());
        } finally {
            if (transport.isConnected()) {
                transport.close();
            }
        }
    }
}
