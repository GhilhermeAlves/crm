package com.becommerce.crm.communication.omnichannel.infrastructure.whatsapp;

import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog.RemoteTemplate;
import com.becommerce.crm.communication.omnichannel.domain.TemplateText;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Lê a lista de modelos da Meta. */
final class MetaTemplateParser {

    /** Tamanho da coluna. O nome é a chave do envio: cortado, ele não serviria. */
    private static final int NAME_MAX = 120;
    private static final Set<String> BUTTONS = Set.of("QUICK_REPLY", "URL", "PHONE_NUMBER");

    private MetaTemplateParser() {
    }

    static List<RemoteTemplate> parse(Map<?, ?> response) {
        List<RemoteTemplate> templates = new ArrayList<>();
        if (response == null || !(response.get("data") instanceof List<?> data)) {
            return templates;
        }
        for (Object item : data) {
            if (item instanceof Map<?, ?> t && t.get("name") != null && t.get("language") != null
                    && text(t.get("name")).length() <= NAME_MAX) {
                templates.add(template(t));
            }
        }
        return templates;
    }

    static URI nextPage(Map<?, ?> response) {
        return response != null && response.get("paging") instanceof Map<?, ?> paging && paging.get("next") != null
                ? URI.create(text(paging.get("next"))) : null;
    }

    private static RemoteTemplate template(Map<?, ?> t) {
        String category = text(t.get("category"));
        String body = "";
        // Modelo de código de acesso tem regras próprias de envio.
        boolean sendable = !"AUTHENTICATION".equals(category);
        if (t.get("components") instanceof List<?> components) {
            for (Object c : components) {
                if (!(c instanceof Map<?, ?> component)) {
                    continue;
                }
                switch (text(component.get("type"))) {
                    case "BODY" -> body = text(component.get("text"));
                    case "HEADER" -> sendable &= "TEXT".equals(text(component.get("format")))
                            && !TemplateText.hasVariables(text(component.get("text")));
                    case "BUTTONS" -> sendable &= buttonsAreFixed(component.get("buttons"));
                    case "FOOTER" -> { }
                    default -> sendable = false;
                }
            }
        }
        return new RemoteTemplate(text(t.get("name")), text(t.get("language")), category, text(t.get("status")),
                body, sendable && !body.isBlank());
    }

    private static boolean buttonsAreFixed(Object buttons) {
        return buttons instanceof List<?> list && list.stream().allMatch(b -> b instanceof Map<?, ?> button
                && BUTTONS.contains(text(button.get("type"))) && !TemplateText.hasVariables(text(button.get("url"))));
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
