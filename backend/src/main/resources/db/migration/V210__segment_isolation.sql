-- =============================================================================
-- V210 — Separação dos dados por especialidade (companies.segment)
-- A mesma empresa, em outra especialidade, enxerga outro conjunto de dados.
-- Fica ao lado do isolamento por empresa: coluna "segment" preenchida por trigger e
-- policy RESTRICTIVE que exige a especialidade ativa. Nada é apagado ao trocar.
-- Tabela nova com company_id: SELECT app.apply_segment_isolation('tabela');
-- =============================================================================

-- Especialidade atual de uma empresa (companies tem RLS: daí SECURITY DEFINER).
CREATE OR REPLACE FUNCTION app.segment_of(p_company_id UUID)
RETURNS VARCHAR
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT c.segment FROM companies c WHERE c.id = p_company_id;
$$;

-- Especialidade da sessão. NULL sem empresa definida (fluxos por token, antes de conhecer a empresa).
-- app.segment_override: só para processos que precisam agir na especialidade inativa (pagamento recebido).
CREATE OR REPLACE FUNCTION app.current_segment()
RETURNS VARCHAR
LANGUAGE sql
STABLE
AS $$
    SELECT CASE WHEN app.current_tenant_id() IS NULL THEN NULL
                ELSE COALESCE(NULLIF(current_setting('app.segment_override', TRUE), ''),
                              app.segment_of(app.current_tenant_id())) END;
$$;

CREATE OR REPLACE FUNCTION app.fill_segment()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.segment IS NULL THEN
        NEW.segment := COALESCE(app.current_segment(), app.segment_of(NEW.company_id));
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE FUNCTION app.apply_segment_isolation(p_table REGCLASS)
RETURNS void
LANGUAGE plpgsql
AS $$
BEGIN
    EXECUTE format('ALTER TABLE %s ADD COLUMN IF NOT EXISTS segment VARCHAR(30)', p_table);
    -- Sem os triggers da tabela: evolução finalizada não aceita UPDATE e o sync de pessoas não deve rodar.
    EXECUTE format('ALTER TABLE %s DISABLE TRIGGER USER', p_table);
    EXECUTE format('UPDATE %s t SET segment = c.segment FROM public.companies c '
                || 'WHERE c.id = t.company_id AND t.segment IS NULL', p_table);
    EXECUTE format('ALTER TABLE %s ENABLE TRIGGER USER', p_table);
    EXECUTE format('ALTER TABLE %s ALTER COLUMN segment SET NOT NULL', p_table);
    -- "00": roda antes dos demais triggers BEFORE INSERT.
    EXECUTE format('DROP TRIGGER IF EXISTS trg_00_fill_segment ON %s', p_table);
    EXECUTE format('CREATE TRIGGER trg_00_fill_segment BEFORE INSERT ON %s '
                || 'FOR EACH ROW EXECUTE FUNCTION app.fill_segment()', p_table);
    EXECUTE format('DROP POLICY IF EXISTS segment_isolation_policy ON %s', p_table);
    EXECUTE format('CREATE POLICY segment_isolation_policy ON %s AS RESTRICTIVE FOR ALL '
                || 'USING ((SELECT app.current_segment()) IS NULL OR segment = (SELECT app.current_segment()))',
                   p_table);
END $$;

-- Só migrations (dono das tabelas) usam.
REVOKE ALL ON FUNCTION app.apply_segment_isolation(REGCLASS) FROM PUBLIC;

-- -----------------------------------------------------------------------------
-- Aplica em todas as tabelas da empresa, menos as que são da empresa inteira.
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_shared TEXT[] := ARRAY[
        -- acesso
        'users', 'user_roles', 'user_permissions', 'roles', 'memberships', 'invitations', 'company_invitations',
        -- configurações gerais
        'company_settings', 'company_mail_settings', 'company_api_keys', 'company_mcp_settings',
        'company_ai_credentials', 'company_holidays', 'company_person_field_settings', 'card_fee_rates',
        'agenda_settings', 'user_scheduling_settings', 'availability_rules', 'availability_overrides',
        'birthday_message_settings', 'report_suggestions',
        'trichology_settings', 'trichology_capture_protocols', 'trichology_finding_catalog', 'trichology_markers',
        -- licença
        'subscriptions', 'billing_accounts', 'billing_invoices', 'patient_billing_companies',
        -- canais, integrações e chat interno
        'omnichannel_channels', 'omnichannel_template_syncs', 'message_templates', 'omnichannel_ignored_contacts',
        'telegram_bot_config', 'telegram_link', 'telegram_link_code', 'telegram_update_seen',
        'integration_execution_logs', 'integration_external_connections', 'integration_inbound_webhooks',
        'integration_outbound_webhooks',
        'agent_presence', 'team_chats', 'team_chat_members', 'team_chat_messages',
        -- IA da empresa (os agentes são por especialidade)
        'agent_config', 'agent_tool', 'ai_company_budget', 'ai_governance_settings', 'ai_usage_ledger',
        -- auditoria, arquivos e numeração
        'audit_logs', 'agent_action_audit', 'storage_objects', 'opportunity_counters', 'omnichannel_ticket_counters'
    ];
    v_table RECORD;
BEGIN
    FOR v_table IN
        SELECT c.oid::regclass AS name
          FROM pg_class c
          JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'company_id' AND NOT a.attisdropped
         WHERE c.relnamespace = 'public'::regnamespace
           AND c.relkind IN ('r', 'p')
           AND c.relrowsecurity
           AND c.relname <> ALL (v_shared)
         ORDER BY c.relname
    LOOP
        PERFORM app.apply_segment_isolation(v_table.name);
    END LOOP;
END $$;

-- -----------------------------------------------------------------------------
-- Unicidade por especialidade: o mesmo CPF, nome ou "padrão" pode existir em cada uma.
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_name TEXT;
    v_def  TEXT;
    v_new  TEXT;
    v_tab  REGCLASS;
BEGIN
    FOREACH v_name IN ARRAY ARRAY[
        'uq_accounting_report_requests', 'uq_agent_profiles_default', 'uq_ai_insights_open_type',
        'uq_anamnesis_models_company_default', 'uq_appointment_types_slug', 'uq_budget_titles_company_title',
        'uq_catalog_items_company_sku', 'uq_chairs_company_name', 'uq_contacts_company_record_number',
        'uk_contacts_email_company', 'uq_customers_code', 'uq_employees_user', 'uq_employees_registration',
        'uq_followup_sequences_company_name', 'uq_job_titles_title', 'uq_omnichannel_close_reasons_name',
        'uq_omnichannel_conversations_channel_phone', 'uq_omnichannel_queues_company_name',
        'uq_omnichannel_quick_replies', 'uq_omnichannel_sla_policies_default',
        'uq_omnichannel_sla_policies_queue', 'uq_opportunity_reasons_name', 'uq_patients_record_number',
        'uq_persons_tax_id', 'uq_sales_orders_number', 'uq_schedule_tags_company_name', 'uq_suppliers_code',
        'uk_tags_name_company']
    LOOP
        SELECT pg_get_indexdef(i.indexrelid), i.indrelid::regclass INTO v_def, v_tab
          FROM pg_index i WHERE i.indexrelid = to_regclass('public.' || v_name);
        IF v_def IS NULL THEN
            RAISE EXCEPTION 'V210: índice % não encontrado', v_name;
        END IF;
        -- Só a primeira ocorrência, que é a da lista de colunas.
        v_new := regexp_replace(v_def, '\mcompany_id\M(?=[,)])', 'company_id, segment');
        IF v_new = v_def THEN
            RAISE EXCEPTION 'V210: índice % sem company_id: %', v_name, v_def;
        END IF;
        IF EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = v_tab AND conname = v_name) THEN
            EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', v_tab, v_name);
        ELSE
            EXECUTE format('DROP INDEX public.%I', v_name);
        END IF;
        EXECUTE v_new;
    END LOOP;
END $$;

-- -----------------------------------------------------------------------------
-- Agendadores (SECURITY DEFINER, sem RLS): só a especialidade ativa de cada empresa.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION app.campaign_scheduler_candidates(p_limit integer)
RETURNS TABLE(campaign_id uuid, company_id uuid)
LANGUAGE sql SECURITY DEFINER SET search_path = public
AS $$
    SELECT c.id, c.company_id
      FROM campaigns c
     WHERE c.status = 'SCHEDULED'
       AND c.scheduled_at IS NOT NULL
       AND c.scheduled_at <= NOW()
       AND c.segment = app.segment_of(c.company_id)
     ORDER BY c.scheduled_at
     LIMIT p_limit;
$$;

CREATE OR REPLACE FUNCTION app.followup_scheduler_candidates(p_limit integer)
RETURNS TABLE(followup_id uuid, company_id uuid, status character varying)
LANGUAGE sql SECURITY DEFINER SET search_path = public
AS $$
    SELECT f.id, f.company_id, f.status
      FROM followups f
     WHERE ((f.status = 'PENDING' AND f.execute_at <= NOW())
        OR (f.status = 'PROCESSING' AND f.processing_started_at < NOW() - INTERVAL '15 minutes'))
       AND f.segment = app.segment_of(f.company_id)
     ORDER BY f.execute_at
     LIMIT p_limit;
$$;

CREATE OR REPLACE FUNCTION app.omnichannel_stuck_messages(
    p_unclaimed_before timestamp without time zone, p_claimed_before timestamp without time zone, p_limit integer)
RETURNS TABLE(message_id uuid, company_id uuid, updated_at timestamp without time zone,
              send_claimed_at timestamp without time zone)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT m.id, m.company_id, m.updated_at, m.send_claimed_at
      FROM omnichannel_messages m
     WHERE m.status = 'PENDING'
       AND m.direction = 'OUTBOUND'
       AND (m.send_claimed_at < p_claimed_before
            OR (m.send_claimed_at IS NULL
                AND m.updated_at < p_unclaimed_before
                AND NOT EXISTS (SELECT 1 FROM followups f
                                 WHERE f.id = m.client_message_id AND f.company_id = m.company_id)))
       AND m.segment = app.segment_of(m.company_id)
     ORDER BY m.updated_at
     LIMIT p_limit;
$$;

CREATE OR REPLACE FUNCTION app.omnichannel_due_flow_runs(p_now timestamp without time zone, p_limit integer)
RETURNS TABLE(id uuid, company_id uuid)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT r.id, r.company_id
      FROM omnichannel_flow_runs r
     WHERE r.status = 'RUNNING' AND r.next_run_at <= p_now
       AND r.segment = app.segment_of(r.company_id)
     ORDER BY r.next_run_at
     LIMIT p_limit;
$$;

CREATE OR REPLACE FUNCTION app.omnichannel_due_schedules(p_now timestamp without time zone, p_limit integer)
RETURNS TABLE(id uuid, company_id uuid)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT s.id, s.company_id
      FROM omnichannel_scheduled_messages s
     WHERE s.status = 'ACTIVE' AND s.next_run_at <= p_now
       AND s.segment = app.segment_of(s.company_id)
     ORDER BY s.next_run_at
     LIMIT p_limit;
$$;

CREATE OR REPLACE FUNCTION app.publication_scheduler_candidates(p_limit integer)
RETURNS TABLE(publication_id uuid, company_id uuid)
LANGUAGE sql SECURITY DEFINER SET search_path = public
AS $$
    SELECT p.id, p.company_id
      FROM publications p
     WHERE p.status = 'SCHEDULED'
       AND p.scheduled_at IS NOT NULL
       AND p.scheduled_at <= NOW()
       AND p.segment = app.segment_of(p.company_id)
     ORDER BY p.scheduled_at
     LIMIT p_limit;
$$;

-- Especialidade de uma cobrança de paciente: o pagamento pode chegar com a outra ativa.
CREATE OR REPLACE FUNCTION app.patient_charge_segment(p_company_id UUID, p_transaction_id UUID)
RETURNS VARCHAR
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT c.segment FROM patient_charges c
     WHERE c.company_id = p_company_id AND c.transaction_id = p_transaction_id;
$$;

REVOKE ALL ON FUNCTION app.segment_of(UUID) FROM PUBLIC;
REVOKE ALL ON FUNCTION app.patient_charge_segment(UUID, UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.segment_of(UUID) TO crm_app;
GRANT EXECUTE ON FUNCTION app.current_segment() TO crm_app;
GRANT EXECUTE ON FUNCTION app.patient_charge_segment(UUID, UUID) TO crm_app;
