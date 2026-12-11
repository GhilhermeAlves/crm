package com.becommerce.crm.sales.pipeline.application.dto;

import java.util.List;
import java.util.UUID;

/** Regra do funil e os canais que podem ser escolhidos. */
public record EntryRuleResponse(EntryRule rule, List<ChannelOption> channels) {

    public record ChannelOption(UUID id, String name) {
    }
}
