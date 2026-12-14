package com.becommerce.crm.integration.application;

import com.becommerce.crm.shared.tenant.context.TenantContext;

import java.util.UUID;
import java.util.function.Supplier;

/** Roda com a empresa no TenantContext e devolve o contexto anterior ao terminar. */
public final class IntegrationTenant {

    private IntegrationTenant() {
    }

    public static <T> T in(UUID companyId, Supplier<T> action) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clearCompanyId();
            }
        }
    }
}
