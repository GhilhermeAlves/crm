package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.QuickReplyRepository;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Atalhos de mensagem da empresa. As variáveis ({{nome}}) são trocadas na tela, antes do envio. */
@Service
public class QuickReplyService {

    private static final Pattern SHORTCUT = Pattern.compile("[\\p{L}\\p{N}_-]{1,30}");

    private final QuickReplyRepository replies;

    public QuickReplyService(QuickReplyRepository replies) {
        this.replies = replies;
    }

    @Transactional(readOnly = true)
    public List<QuickReplyResponse> list(UUID companyId) {
        return inTenant(companyId, () -> replies.findAll(companyId));
    }

    @Transactional
    public QuickReplyResponse create(UUID companyId, QuickReplyRequest request) {
        QuickReplyResponse reply = clean(UUID.randomUUID(), request);
        return saving(companyId, reply, () -> {
            replies.add(companyId, reply);
            return reply;
        });
    }

    @Transactional
    public QuickReplyResponse update(UUID companyId, UUID id, QuickReplyRequest request) {
        QuickReplyResponse reply = clean(id, request);
        return saving(companyId, reply, () -> {
            if (!replies.update(companyId, reply)) {
                throw new OmnichannelNotFoundException(id, "Atalho");
            }
            return reply;
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID id) {
        if (!inTenant(companyId, () -> replies.delete(companyId, id))) {
            throw new OmnichannelNotFoundException(id, "Atalho");
        }
    }

    private static QuickReplyResponse saving(UUID companyId, QuickReplyResponse reply,
                                             Supplier<QuickReplyResponse> action) {
        try {
            return inTenant(companyId, action);
        } catch (DuplicateKeyException e) {
            throw new OmnichannelConflictException("Já existe o atalho /" + reply.shortcut() + ".");
        }
    }

    private static QuickReplyResponse clean(UUID id, QuickReplyRequest request) {
        String shortcut = request.shortcut().trim().replaceFirst("^/", "").toLowerCase(Locale.ROOT);
        if (!SHORTCUT.matcher(shortcut).matches()) {
            throw new OmnichannelValidationException(
                    "Use até 30 letras, números, hífen ou sublinhado no atalho, sem espaços.");
        }
        return new QuickReplyResponse(id, shortcut, request.body().trim());
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
