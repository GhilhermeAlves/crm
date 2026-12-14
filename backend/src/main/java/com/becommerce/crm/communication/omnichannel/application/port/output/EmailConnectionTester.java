package com.becommerce.crm.communication.omnichannel.application.port.output;

/** Testa login IMAP e SMTP de uma conta de e-mail antes de salvar o canal. */
public interface EmailConnectionTester {

    /** Configuração já resolvida (servidores e portas preenchidos). */
    record EmailAccount(String address, String username, String password,
                        String imapHost, int imapPort, String smtpHost, int smtpPort, boolean smtpSsl) {
        @Override
        public String toString() {
            return "EmailAccount[address=" + address + ", imap=" + imapHost + ", smtp=" + smtpHost + "]";
        }
    }

    /** @return {@code null} se conectou; senão, a mensagem para o usuário. */
    String test(EmailAccount account);
}
