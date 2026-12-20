package com.becommerce.crm.identity.application.service;

import com.becommerce.crm.communication.notification.application.EmailSender;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.identity.application.port.output.PasswordEncoder;
import com.becommerce.crm.identity.application.port.output.UserRepository;
import com.becommerce.crm.identity.domain.User;
import com.becommerce.crm.identity.domain.event.AccountsClosedEvent;
import com.becommerce.crm.identity.domain.exception.UserNotFoundException;
import com.becommerce.crm.identity.domain.valueobject.Email;
import com.becommerce.crm.identity.membership.application.port.output.MembershipRepository;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceDeleteTest {

    private final UserRepository users = mock(UserRepository.class);
    private final EventPublisher events = mock(EventPublisher.class);
    private final UserService service = new UserService(users, mock(PasswordEncoder.class), events,
            mock(MembershipRepository.class), mock(CompanyRepository.class), mock(EmailSender.class), "");
    private final UUID companyId = UUID.randomUUID();

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private User user() {
        User user = User.createInvited(new Email("ana@clinica.com"), "Ana", "Souza", companyId, null);
        user.setId(UUID.randomUUID());
        return user;
    }

    @Test
    void lastCompanyClosesTheAccountAndAsksToRemoveTheLogin() {
        TenantContext.setCompanyId(companyId);
        User user = user();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(users.releaseFromCompany(user.getId(), companyId)).thenReturn(Optional.of("kc-ana"));

        service.deleteUser(user.getId());

        verify(users).releaseFromCompany(user.getId(), companyId);
        verify(events).publish(new AccountsClosedEvent(List.of("kc-ana")));
        verify(users, never()).save(any());
    }

    @Test
    void userStillInAnotherCompanyKeepsTheLogin() {
        TenantContext.setCompanyId(companyId);
        User user = user();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(users.releaseFromCompany(user.getId(), companyId)).thenReturn(Optional.empty());

        service.deleteUser(user.getId());

        verify(events, never()).publish(any(AccountsClosedEvent.class));
    }

    @Test
    void unknownUserIsRejected() {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.deleteUser(id));
        verify(users, never()).releaseFromCompany(any(), any());
    }
}
