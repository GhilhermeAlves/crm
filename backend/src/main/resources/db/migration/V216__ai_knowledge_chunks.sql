-- V216__ai_knowledge_chunks.sql
-- Trechos dos documentos da base de conhecimento. Antes, cada documento era um bloco só e a IA recebia
-- apenas os primeiros 1.200 caracteres dele. Agora cada trecho (~900 a 1.200 caracteres, com o título da
-- seção) entra na busca sozinho. Os trechos são refeitos pelo backend a cada gravação do documento; os
-- documentos que já existem são divididos pelo job de reprocessamento (app.knowledge_chunk_candidates).

CREATE TABLE ai_knowledge_chunks (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    document_id    UUID NOT NULL REFERENCES ai_knowledge_documents (id) ON DELETE CASCADE,
    position       INT NOT NULL,
    heading        VARCHAR(200),
    content        TEXT NOT NULL,
    search_vector  TSVECTOR,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ai_knowledge_chunks_position UNIQUE (document_id, position)
);

-- Títulos do documento e da seção com peso A, texto com peso B. O backend refaz os trechos a cada gravação
-- do documento, então o título do documento aqui está sempre em dia.
CREATE OR REPLACE FUNCTION app.ai_knowledge_chunk_search_vector()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_title TEXT;
BEGIN
    SELECT d.title INTO v_title FROM ai_knowledge_documents d WHERE d.id = NEW.document_id;
    NEW.search_vector :=
        setweight(to_tsvector('portuguese'::regconfig, coalesce(v_title, '') || ' ' || coalesce(NEW.heading, '')), 'A')
        || setweight(to_tsvector('portuguese'::regconfig, coalesce(NEW.content, '')), 'B');
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION app.ai_knowledge_chunk_search_vector() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.ai_knowledge_chunk_search_vector() TO crm_app;

CREATE TRIGGER trg_ai_knowledge_chunk_search_vector
    BEFORE INSERT OR UPDATE OF heading, content ON ai_knowledge_chunks
    FOR EACH ROW EXECUTE FUNCTION app.ai_knowledge_chunk_search_vector();

CREATE INDEX idx_ai_knowledge_chunks_document ON ai_knowledge_chunks (document_id, position);
CREATE INDEX idx_ai_knowledge_chunks_company ON ai_knowledge_chunks (company_id);
CREATE INDEX idx_ai_knowledge_chunks_search ON ai_knowledge_chunks USING GIN (search_vector);

ALTER TABLE ai_knowledge_chunks ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_knowledge_chunks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_knowledge_chunks
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON ai_knowledge_chunks TO crm_app;

-- Separação por especialidade (V210), como o documento.
SELECT app.apply_segment_isolation('public.ai_knowledge_chunks'::regclass);

-- Documentos prontos ainda sem trechos, na especialidade ativa da empresa (mesmo padrão da V210).
CREATE OR REPLACE FUNCTION app.knowledge_chunk_candidates(p_limit integer)
RETURNS TABLE(document_id uuid, company_id uuid)
LANGUAGE sql SECURITY DEFINER SET search_path = public
AS $$
    SELECT d.id, d.company_id
      FROM ai_knowledge_documents d
     WHERE d.processing_status = 'READY'
       AND d.segment = app.segment_of(d.company_id)
       AND NOT EXISTS (SELECT 1 FROM ai_knowledge_chunks ch WHERE ch.document_id = d.id)
     ORDER BY d.created_at
     LIMIT p_limit;
$$;

REVOKE ALL ON FUNCTION app.knowledge_chunk_candidates(integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.knowledge_chunk_candidates(integer) TO crm_app;
