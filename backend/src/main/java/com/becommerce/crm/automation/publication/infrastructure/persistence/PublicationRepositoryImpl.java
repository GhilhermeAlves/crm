package com.becommerce.crm.automation.publication.infrastructure.persistence;

import com.becommerce.crm.automation.publication.application.port.output.PublicationRepository;
import com.becommerce.crm.automation.publication.domain.Publication;
import com.becommerce.crm.automation.publication.domain.PublicationStatus;
import com.becommerce.crm.automation.publication.domain.PublicationType;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PublicationRepositoryImpl implements PublicationRepository {

    private final PublicationJpaRepository jpa;

    public PublicationRepositoryImpl(PublicationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Publication save(Publication publication) {
        return toDomain(jpa.save(toEntity(publication)));
    }

    @Override
    public Optional<Publication> findById(UUID id) {
        return jpa.findById(id).map(PublicationRepositoryImpl::toDomain);
    }

    @Override
    public List<Publication> list(UUID companyId, PublicationStatus status, String from, String to, String q) {
        LocalDateTime fromTs = parseDate(from, true);
        LocalDateTime toTs = parseDate(to, false);
        String qq = (q == null || q.isBlank()) ? null : q.trim();
        String st = status == null ? null : status.name();
        return jpa.search(companyId, st, fromTs, toTs, qq).stream().map(PublicationRepositoryImpl::toDomain).toList();
    }

    @Override
    public void delete(UUID id) { jpa.deleteById(id); }

    @Override
    public long countByStatus(UUID companyId, PublicationStatus status) {
        return jpa.countByStatus(companyId, status.name());
    }

    @Override
    public long countScheduledInRange(UUID companyId, String from, String to) {
        return jpa.countScheduledInRange(companyId, parseDate(from, true), parseDate(to, false));
    }

    private static LocalDateTime parseDate(String raw, boolean start) {
        if (raw == null || raw.isBlank()) return null;
        LocalDate d;
        try {
            d = LocalDate.parse(raw);
        } catch (java.time.format.DateTimeParseException e) {
            throw new com.becommerce.crm.automation.publication.domain.exception.PublicationValidationException(
                    "Período inválido. Use o formato AAAA-MM-DD.");
        }
        return start ? d.atStartOfDay() : d.plusDays(1).atStartOfDay().minusNanos(1);
    }

    private static PublicationJpaEntity toEntity(Publication p) {
        PublicationJpaEntity e = new PublicationJpaEntity();
        e.setId(p.getId()); e.setCompanyId(p.getCompanyId()); e.setTitle(p.getTitle()); e.setCaption(p.getCaption());
        e.setType(p.getType().name()); e.setStatus(p.getStatus().name()); e.setScheduledAt(p.getScheduledAt());
        e.setTimezone(p.getTimezone()); e.setPublishedAt(p.getPublishedAt()); e.setFailureReason(p.getFailureReason());
        e.setCreatedBy(p.getCreatedBy()); e.setCreatedAt(p.getCreatedAt()); e.setUpdatedAt(p.getUpdatedAt());
        return e;
    }

    private static Publication toDomain(PublicationJpaEntity e) {
        return Publication.reconstitute(e.getId(), e.getCompanyId(), e.getTitle(), e.getCaption(),
                PublicationType.valueOf(e.getType()), PublicationStatus.valueOf(e.getStatus()),
                e.getScheduledAt(), e.getTimezone(), e.getPublishedAt(), e.getFailureReason(), e.getCreatedBy(),
                e.getCreatedAt(), e.getUpdatedAt());
    }
}
