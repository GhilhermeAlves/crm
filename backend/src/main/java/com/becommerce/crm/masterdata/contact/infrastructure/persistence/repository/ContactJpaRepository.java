package com.becommerce.crm.masterdata.contact.infrastructure.persistence.repository;

import com.becommerce.crm.masterdata.contact.infrastructure.persistence.entity.ContactJpaEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContactJpaRepository extends JpaRepository<ContactJpaEntity, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query(value = "UPDATE contacts SET email_opt_out_at = NULL WHERE company_id = :c AND id = :id",
            nativeQuery = true)
    int clearEmailOptOut(@Param("c") UUID companyId, @Param("id") UUID contactId);

    long countByCompanyIdAndDeletedAtIsNull(UUID companyId);

    List<ContactJpaEntity> findByCompanyIdAndDeletedAtIsNullOrderByFirstNameAscLastNameAsc(UUID companyId);

    List<ContactJpaEntity> findByCompanyIdAndPatientTrueAndDeletedAtIsNullOrderByFirstNameAscLastNameAsc(UUID companyId);

    Optional<ContactJpaEntity> findFirstByCompanyIdAndPhoneAndDeletedAtIsNull(UUID companyId, String phone);

    boolean existsByCompanyIdAndRecordNumber(UUID companyId, String recordNumber);

    boolean existsByCompanyIdAndRecordNumberAndIdNot(UUID companyId, String recordNumber, UUID id);

    boolean existsByCompanyIdAndEmailAndDeletedAtIsNull(UUID companyId, String email);

    boolean existsByCompanyIdAndEmailAndDeletedAtIsNullAndIdNot(UUID companyId, String email, UUID id);
}