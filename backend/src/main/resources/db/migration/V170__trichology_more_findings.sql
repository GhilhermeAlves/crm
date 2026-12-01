-- ===========================================================================
-- V170 — Mais achados no catálogo de tricoscopia, para a leitura de imagens pela IA
-- sustentar as hipóteses (psoríase, cicatriciais, infecciosas, haste).
-- Só entra nas empresas que já têm catálogo (as novas recebem pelo TrichologySeeder);
-- código já existente não é duplicado. Tabela com RLS → por empresa.
-- ===========================================================================
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::TEXT, TRUE);
        CONTINUE WHEN NOT EXISTS (SELECT 1 FROM trichology_finding_catalog f WHERE f.company_id = c.id);
        INSERT INTO trichology_finding_catalog (id, company_id, code, label, active)
        SELECT gen_random_uuid(), c.id, v.code, v.label, TRUE
        FROM (VALUES ('RED_DOTS', 'Pontos vermelhos'),
                     ('GLOMERULAR_VESSELS', 'Vasos glomerulares / em alça'),
                     ('THICK_WHITE_SCALES', 'Escamas brancas espessas (prateadas)'),
                     ('YELLOW_GREASY_SCALES', 'Escamas amareladas gordurosas'),
                     ('WHITE_PATCHES', 'Áreas brancas sem óstios (cicatriciais)'),
                     ('EMPTY_FOLLICLES', 'Óstios vazios'),
                     ('PERIPILAR_CASTS', 'Cilindros peripilares'),
                     ('FOLLICULAR_PUSTULES', 'Pústulas foliculares'),
                     ('TUFTED_HAIRS', 'Tufos de fios (politriquia)'),
                     ('FOLLICULAR_PLUGS', 'Tampões foliculares'),
                     ('BLUE_GRAY_DOTS', 'Pontos azul-acinzentados'),
                     ('COMMA_CORKSCREW_HAIRS', 'Pelos em vírgula ou saca-rolhas'),
                     ('FLAME_HAIRS', 'Pelos em chama / coiled'),
                     ('TRICHORRHEXIS_NODOSA', 'Tricorrexe nodosa'),
                     ('SERUM_CRUSTS', 'Crostas / exsudato'),
                     ('NITS', 'Lêndeas')) AS v(code, label)
        WHERE NOT EXISTS (SELECT 1 FROM trichology_finding_catalog f
                          WHERE f.company_id = c.id AND f.code = v.code);
    END LOOP;
    PERFORM set_config('app.current_company_id', '', TRUE);
END $$;
