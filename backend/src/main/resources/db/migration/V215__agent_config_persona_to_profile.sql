-- V215__agent_config_persona_to_profile.sql
-- A persona escrita na página antiga (Configurações › Agente de IA › Configuração geral) passa a morar só
-- na lista de agentes. A V202 copiou essa persona uma vez para o agente padrão; o que foi editado depois na
-- página antiga não chegava ao agente. Aqui a lista recebe a versão mais nova:
--   * o agente copiado pela V202 (mesmo nome, sem modelo de IA pronta) é atualizado quando a página antiga
--     foi salva depois dele;
--   * sem esse agente, ele é criado: padrão se a empresa ainda não tem padrão, senão mais um da lista.
-- A página antiga podia agendar; o agente copiado veio com "pode agendar" desligado (padrão da coluna). Ele é
-- ligado quando a persona vem da página antiga ou quando o agente nunca foi editado na lista.
-- Roda empresa a empresa com o tenant setado, por causa do RLS FORCE (e da especialidade ativa, V210).

DO $$
DECLARE
    c              RECORD;
    ac             RECORD;
    p              RECORD;
    v_name         TEXT;
    v_instructions TEXT;
    v_can_schedule CONSTANT JSONB := '{"can_schedule": true}'::jsonb;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);

        SELECT * INTO ac FROM agent_config WHERE company_id = c.id;
        IF NOT FOUND THEN
            CONTINUE;
        END IF;
        -- Nada escrito na página antiga: não há persona para levar.
        IF COALESCE(TRIM(ac.agent_name), '') = '' AND COALESCE(TRIM(ac.persona), '') = ''
           AND COALESCE(TRIM(ac.objective), '') = '' AND COALESCE(TRIM(ac.system_prompt), '') = ''
           AND jsonb_array_length(COALESCE(ac.rules, '[]'::jsonb)) = 0
           AND jsonb_array_length(COALESCE(ac.instructions, '[]'::jsonb)) = 0 THEN
            CONTINUE;
        END IF;

        v_name := COALESCE(NULLIF(TRIM(ac.agent_name), ''), 'Léo');
        v_instructions := CASE
            WHEN jsonb_array_length(COALESCE(ac.instructions, '[]'::jsonb)) > 0
                THEN (SELECT string_agg(value, E'\n') FROM jsonb_array_elements_text(ac.instructions))
            ELSE ac.system_prompt
        END;

        SELECT id, created_at, updated_at INTO p
          FROM agent_profiles
         WHERE company_id = c.id AND template_code IS NULL AND lower(name) = lower(v_name)
         ORDER BY is_default DESC, created_at
         LIMIT 1;

        IF FOUND THEN
            -- agent_config.updated_at é hora local do servidor (TIMESTAMP sem fuso).
            IF (ac.updated_at AT TIME ZONE 'America/Sao_Paulo') > p.updated_at THEN
                UPDATE agent_profiles
                   SET description        = ac.agent_description,
                       persona            = ac.persona,
                       objective          = ac.objective,
                       tone               = ac.tone,
                       instructions       = v_instructions,
                       rules_conversation = COALESCE(ac.rules, '[]'::jsonb),
                       behavior_flags     = behavior_flags || v_can_schedule,
                       updated_at         = now()
                 WHERE id = p.id;
            ELSIF p.updated_at <= p.created_at + INTERVAL '1 minute' THEN
                UPDATE agent_profiles SET behavior_flags = behavior_flags || v_can_schedule WHERE id = p.id;
            END IF;
        ELSE
            INSERT INTO agent_profiles (company_id, name, description, persona, objective, tone, instructions,
                                        rules_conversation, voice_enabled, is_active, is_default, status,
                                        behavior_flags, created_at, updated_at)
            VALUES (c.id, v_name, ac.agent_description, ac.persona, ac.objective, ac.tone, v_instructions,
                    COALESCE(ac.rules, '[]'::jsonb), ac.voice_reply_mode IS DISTINCT FROM 'NEVER', TRUE,
                    NOT EXISTS (SELECT 1 FROM agent_profiles d WHERE d.company_id = c.id AND d.is_default),
                    'LIGADO',
                    '{"use_emojis": false, "handoff_on_unknown": true, "can_schedule": true, "debounce_messages": true, "understand_audio": true, "reply_with_audio": false}'::jsonb,
                    now(), now());
        END IF;
    END LOOP;
END $$;
