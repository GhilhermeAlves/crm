package com.becommerce.auth.application.identity.port.output;

import java.util.UUID;

/** Grava o último acesso do usuário quando a sessão do gateway é criada (login). */
public interface LoginRecorder {

    /** Nunca falha o login: erros só são registrados em log. */
    void recordLogin(UUID userId, String email);

    LoginRecorder NOOP = (userId, email) -> { };
}
