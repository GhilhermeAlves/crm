package com.becommerce.crm.automation.publication.application.service;

import com.becommerce.crm.automation.publication.application.dto.UpsertPublicationRequest;
import com.becommerce.crm.automation.publication.application.port.output.PublicationAssetRepository;
import com.becommerce.crm.automation.publication.application.port.output.PublicationRepository;
import com.becommerce.crm.automation.publication.application.port.output.SocialPublisherPort;
import com.becommerce.crm.automation.publication.domain.Publication;
import com.becommerce.crm.automation.publication.domain.PublicationStatus;
import com.becommerce.crm.automation.publication.domain.PublicationType;
import com.becommerce.crm.automation.publication.domain.exception.PublicationValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Sem integração real com a Meta: rascunho funciona; publicar e agendar são recusados. */
class PublicationServiceTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();

    private final PublicationRepository repository = mock(PublicationRepository.class);
    private PublicationService service;
    private Publication last;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<SocialPublisherPort> none = mock(ObjectProvider.class);
        when(none.orderedStream()).thenReturn(Stream.empty());
        when(repository.save(any())).thenAnswer(i -> {
            last = i.getArgument(0);
            return last;
        });
        when(repository.findById(any())).thenAnswer(i -> Optional.ofNullable(last));
        service = new PublicationService(repository, mock(PublicationAssetRepository.class), null, null, null, none);
    }

    private static UpsertPublicationRequest request(LocalDateTime scheduledAt, boolean publishNow) {
        return new UpsertPublicationRequest("Título", "Legenda", PublicationType.POST, List.of(), List.of(),
                scheduledAt, null, publishNow);
    }

    @Test
    void rascunhoPodeSerSalvoSemMidia() {
        assertThat(service.create(COMPANY, request(null, false), USER).status()).isEqualTo(PublicationStatus.DRAFT);
    }

    @Test
    void publicarSemIntegracaoNaoViraPublicado() {
        service.create(COMPANY, request(null, false), USER);

        assertThatThrownBy(() -> service.publishNow(COMPANY, last.getId(), USER))
                .isInstanceOf(PublicationValidationException.class).hasMessageContaining("ainda não está disponível");
        assertThat(last.getStatus()).isEqualTo(PublicationStatus.DRAFT);
    }
}
