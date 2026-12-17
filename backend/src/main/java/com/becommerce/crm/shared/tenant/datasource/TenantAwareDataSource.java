package com.becommerce.crm.shared.tenant.datasource;

import com.becommerce.crm.shared.tenant.context.TenantContext;
import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.slf4j.LoggerFactory;

public class TenantAwareDataSource implements DataSource {

    private static final org.slf4j.Logger log = LoggerFactory.getLogger(TenantAwareDataSource.class);

    private final DataSource delegate;

    public TenantAwareDataSource(DataSource delegate) {
        this.delegate = delegate;
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection connection = delegate.getConnection();
        TenantSnapshot initial = new TenantSnapshot();
        applyTenantContext(connection, initial, true);
        return wrap(connection, initial);
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        Connection connection = delegate.getConnection(username, password);
        TenantSnapshot initial = new TenantSnapshot();
        applyTenantContext(connection, initial, true);
        return wrap(connection, initial);
    }

    /**
     * Envolve a conexão em um proxy que reaplica o contexto de tenant (GUCs)
     * antes de cada statement. Assim, mudanças no {@link TenantContext} no meio
     * de uma transação (ex.: provisionar uma empresa nova em createCompany)
     * são refletidas na conexão reutilizada, sem violar as policies RLS (V019).
     *
     * <p>Os GUCs só são reemitidos quando o contexto muda, evitando overhead e
     * spam de log em operações de leitura frequentes.
     */
    private Connection wrap(Connection target, TenantSnapshot initial) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new TenantAwareConnectionHandler(target, initial));
    }

    private static class TenantSnapshot {
        final UUID companyId;
        final String keycloakSub;
        final String identityEmail;
        final String resetToken;
        final String segmentOverride;

        TenantSnapshot() {
            this.companyId = TenantContext.getCompanyId();
            this.keycloakSub = TenantContext.getKeycloakSub();
            this.identityEmail = TenantContext.getIdentityEmail();
            this.resetToken = TenantContext.getResetToken();
            this.segmentOverride = TenantContext.getSegmentOverride();
        }

        boolean sameAs(TenantSnapshot other) {
            return other != null
                    && Objects.equals(this.companyId, other.companyId)
                    && Objects.equals(this.keycloakSub, other.keycloakSub)
                    && Objects.equals(this.identityEmail, other.identityEmail)
                    && Objects.equals(this.resetToken, other.resetToken)
                    && Objects.equals(this.segmentOverride, other.segmentOverride);
        }
    }

    private class TenantAwareConnectionHandler implements InvocationHandler {
        private final Connection target;
        private TenantSnapshot applied;
        private boolean inTransaction;

        TenantAwareConnectionHandler(Connection target, TenantSnapshot applied) {
            this.target = target;
            this.applied = applied;
            this.inTransaction = false;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (isStatementFactory(name)) {
                ensureContextApplied();
            } else if ("setAutoCommit".equals(name)) {
                boolean autoCommit = (Boolean) args[0];
                inTransaction = !autoCommit;
                if (inTransaction) {
                    ensureContextApplied();
                }
            } else if ("commit".equals(name) || "rollback".equals(name)) {
                inTransaction = false;
            }
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        private void ensureContextApplied() throws SQLException {
            TenantSnapshot current = new TenantSnapshot();
            if (current.sameAs(applied)) {
                return;
            }
            // Durante uma transação, apenas reaplicamos os GUCs cujo valor está
            // presente (SET), e NUNCA fazemos RESET dos GUCs previamente definidos.
            // Isso evita que o flush no commit (que ocorre depois que os services
            // limpam o TenantContext em finally) viole as policies RLS (V019):
            // o comando INSERT no commit enxerga app.current_tenant_id() ainda
            // apontando para a empresa da transação.
            applyTenantContext(target, current, !inTransaction);
            applied = current;
        }

        private boolean isStatementFactory(String name) {
            return "createStatement".equals(name)
                    || "prepareStatement".equals(name)
                    || "prepareCall".equals(name);
        }
    }

    /**
     * Aplica os GUCs de contexto de tenant na conexão, refletindo o snapshot atual.
     */
    private void applyTenantContext(Connection connection, TenantSnapshot ctx, boolean reset) throws SQLException {
        try (var stmt = connection.createStatement()) {
            if (ctx.keycloakSub != null && !ctx.keycloakSub.isBlank()) {
                String safeSub = ctx.keycloakSub.replace("'", "''");
                stmt.execute("SET app.current_keycloak_sub = '" + safeSub + "'");
            } else if (reset) {
                stmt.execute("RESET app.current_keycloak_sub");
            }
            if (ctx.identityEmail != null && !ctx.identityEmail.isBlank()) {
                String safeEmail = ctx.identityEmail.replace("'", "''");
                stmt.execute("SET app.current_identity_email = '" + safeEmail + "'");
            } else if (reset) {
                stmt.execute("RESET app.current_identity_email");
            }
            if (ctx.resetToken != null && !ctx.resetToken.isBlank()) {
                String safeToken = ctx.resetToken.replace("'", "''");
                stmt.execute("SET app.current_reset_token = '" + safeToken + "'");
            } else if (reset) {
                stmt.execute("RESET app.current_reset_token");
            }
            if (ctx.segmentOverride != null && !ctx.segmentOverride.isBlank()) {
                String safeSegment = ctx.segmentOverride.replace("'", "''");
                stmt.execute("SET app.segment_override = '" + safeSegment + "'");
            } else if (reset || ctx.companyId != null) {
                // Com empresa definida, a troca de especialidade não pode sobrar do contexto anterior.
                stmt.execute("RESET app.segment_override");
            }
            if (ctx.companyId != null) {
                String safeId = ctx.companyId.toString();
                stmt.execute("SET app.current_company_id = '" + safeId + "'");
                log.info("[TENANT] conn={} SET app.current_company_id = {}", System.identityHashCode(connection), safeId);
            } else if (reset) {
                stmt.execute("RESET app.current_company_id");
                log.info("[TENANT] conn={} RESET app.current_company_id (no tenant context)", System.identityHashCode(connection));
            }
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return delegate.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        delegate.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        delegate.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return delegate.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return delegate.getParentLogger();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface.isInstance(this)) {
            return iface.cast(this);
        }
        return delegate.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return iface.isInstance(this) || delegate.isWrapperFor(iface);
    }
}