package com.becommerce.crm.identity.invitation.infrastructure.persistence;

import com.becommerce.crm.identity.invitation.application.port.output.CompanyInvitationDocumentRepository;
import com.becommerce.crm.identity.invitation.domain.CompanyInvitationDocument;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CompanyInvitationDocumentJdbcRepository implements CompanyInvitationDocumentRepository {

    private static final String COLUMNS = "id, invitation_id, inviter_company_id, storage_object_id, file_name, "
            + "content_type, size_bytes, created_at";

    private static final RowMapper<CompanyInvitationDocument> MAPPER = (rs, i) -> new CompanyInvitationDocument(
            rs.getObject("id", UUID.class),
            rs.getObject("invitation_id", UUID.class),
            rs.getObject("inviter_company_id", UUID.class),
            rs.getObject("storage_object_id", UUID.class),
            rs.getString("file_name"),
            rs.getString("content_type"),
            rs.getLong("size_bytes"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public CompanyInvitationDocumentJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public CompanyInvitationDocument save(CompanyInvitationDocument d) {
        jdbc.update("INSERT INTO company_invitation_documents (" + COLUMNS + ") VALUES (:id, :invitationId, "
                        + ":inviterCompanyId, :storageObjectId, :fileName, :contentType, :sizeBytes, :createdAt)",
                new MapSqlParameterSource()
                        .addValue("id", d.id())
                        .addValue("invitationId", d.invitationId())
                        .addValue("inviterCompanyId", d.inviterCompanyId())
                        .addValue("storageObjectId", d.storageObjectId())
                        .addValue("fileName", d.fileName())
                        .addValue("contentType", d.contentType())
                        .addValue("sizeBytes", d.sizeBytes())
                        .addValue("createdAt", Timestamp.valueOf(d.createdAt())));
        return d;
    }

    @Override
    public List<CompanyInvitationDocument> findByInvitationId(UUID invitationId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM company_invitation_documents "
                        + "WHERE invitation_id = :id ORDER BY created_at",
                new MapSqlParameterSource("id", invitationId), MAPPER);
    }

    @Override
    public Optional<CompanyInvitationDocument> findById(UUID documentId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM company_invitation_documents WHERE id = :id",
                new MapSqlParameterSource("id", documentId), MAPPER).stream().findFirst();
    }

    @Override
    public void deleteById(UUID documentId) {
        jdbc.update("DELETE FROM company_invitation_documents WHERE id = :id",
                new MapSqlParameterSource("id", documentId));
    }
}
