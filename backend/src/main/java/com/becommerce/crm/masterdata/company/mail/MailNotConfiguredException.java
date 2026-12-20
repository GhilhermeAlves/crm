package com.becommerce.crm.masterdata.company.mail;

/** A empresa não configurou a conta de e-mail. */
public class MailNotConfiguredException extends RuntimeException {
    public MailNotConfiguredException() {
        super("Configure o e-mail da empresa.");
    }
}
