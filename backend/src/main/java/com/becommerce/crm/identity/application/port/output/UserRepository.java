package com.becommerce.crm.identity.application.port.output;

import com.becommerce.crm.identity.domain.User;
import com.becommerce.crm.identity.domain.UserStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    User save(User user);
    Optional<User> findById(UUID id);
    Optional<User> findByEmail(String email);
    Optional<User> findByPhone(String phoneE164);
    Optional<User> findByInviteToken(String token);
    Optional<User> findByKeycloakSub(String keycloakSub);
    List<User> findAllByCompanyId(UUID companyId);
    boolean existsByEmail(String email);

    /**
     * Tira o usuário da empresa. Se ele não estiver ativo em nenhuma outra, a conta é encerrada e
     * o e-mail fica livre; devolve então o keycloak_sub para apagar o login.
     */
    Optional<String> releaseFromCompany(UUID userId, UUID companyId);
    boolean existsByEmailAndIdNot(String email, UUID id);
    void deleteById(UUID id);

    PageResult findByCompanyIdWithFilters(UUID companyId, String search, UserStatus status,
                                          int page, int pageSize, String sortBy, String sortDirection);

    record PageResult(List<User> content, long totalElements) {}
}
