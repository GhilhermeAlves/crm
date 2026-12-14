package com.becommerce.crm.integration.application;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Os 15 grupos de eventos que um aviso de saída pode assinar. */
public final class OutboundEventCatalog {

    public record Event(String type, String label) {
    }

    public record Group(String key, String label, List<Event> events) {
    }

    public static final List<Group> GROUPS = List.of(
            new Group("messages", "Mensagens", List.of(
                    new Event("message.received", "Mensagem recebida"),
                    new Event("message.sent", "Mensagem enviada"))),
            new Group("conversations", "Conversa", List.of(
                    new Event("conversation.opened", "Conversa aberta (protocolo novo)"),
                    new Event("conversation.resolved", "Conversa finalizada"),
                    new Event("conversation.assigned", "Responsável alterado"),
                    new Event("conversation.queue_changed", "Setor alterado"))),
            new Group("contacts", "Contato", List.of(
                    new Event("contact.created", "Contato criado"),
                    new Event("contact.updated", "Contato alterado"),
                    new Event("contact.deleted", "Contato apagado"))),
            new Group("deals", "Negócio", List.of(
                    new Event("deal.created", "Negócio criado"),
                    new Event("deal.stage_changed", "Negócio mudou de etapa"),
                    new Event("deal.won", "Negócio ganho"),
                    new Event("deal.lost", "Negócio perdido"))),
            new Group("tasks", "Tarefa", List.of(
                    new Event("task.created", "Tarefa criada"),
                    new Event("task.completed", "Tarefa concluída"))),
            new Group("billing", "Cobrança", List.of(
                    new Event("billing.transaction_changed", "Lançamento financeiro alterado"))),
            new Group("appointments", "Agendamento", List.of(
                    new Event("appointment.created", "Agendamento criado"),
                    new Event("appointment.rescheduled", "Agendamento remarcado"),
                    new Event("appointment.status_changed", "Situação do agendamento alterada"),
                    new Event("appointment.canceled", "Agendamento cancelado"))),
            new Group("campaigns", "Campanha", List.of(
                    new Event("campaign.scheduled", "Campanha agendada"),
                    new Event("campaign.paused", "Campanha pausada"),
                    new Event("campaign.canceled", "Campanha cancelada"))),
            new Group("ai_goals", "Objetivo da IA", List.of(
                    new Event("ai.handoff", "IA passou a conversa para pessoas"))),
            new Group("numbers", "Número", List.of(
                    new Event("channel.created", "Número cadastrado"),
                    new Event("channel.updated", "Número alterado"))),
            new Group("templates", "Modelo", List.of(
                    new Event("template.created", "Modelo criado"),
                    new Event("template.updated", "Modelo alterado"))),
            new Group("flows", "Fluxo", List.of(
                    new Event("flow.started", "Fluxo iniciado"),
                    new Event("flow.finished", "Fluxo concluído"))),
            new Group("tickets", "Protocolo", List.of(
                    new Event("ticket.opened", "Protocolo aberto"),
                    new Event("ticket.closed", "Protocolo encerrado"))),
            new Group("integrations", "Receber dados", List.of(
                    new Event("integration.data_received", "Dados recebidos por link"))),
            new Group("patients", "Paciente", List.of(
                    new Event("patient.created", "Paciente cadastrado"))));

    public static final Set<String> TYPES = GROUPS.stream()
            .flatMap(g -> g.events().stream()).map(Event::type).collect(Collectors.toUnmodifiableSet());

    private OutboundEventCatalog() {
    }
}
