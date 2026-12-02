package com.becommerce.crm;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CrmApplication {

    /**
     * Fuso único do sistema: horário de Brasília. Os carimbos LocalDateTime (criado/alterado em,
     * envio, aprovação) e os horários digitados (tarefas, follow-ups) ficam no mesmo relógio,
     * e a sessão JDBC herda o fuso (now() do Postgres também em Brasília). Ver V169.
     */
    public static final String SYSTEM_ZONE = "America/Sao_Paulo";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(SYSTEM_ZONE));
        SpringApplication.run(CrmApplication.class, args);
    }
}