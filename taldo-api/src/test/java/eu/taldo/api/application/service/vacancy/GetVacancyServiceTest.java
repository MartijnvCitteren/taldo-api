package eu.taldo.api.application.service.vacancy;

import static eu.taldo.api.testSupport.VacancyFactory.EMPLOYER_ID;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.testSupport.VacancyFactory;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetVacancyServiceTest {

  @Mock private VacancyRepository vacancyRepository;

  @InjectMocks private GetVacancyService service;

  @Test
  @DisplayName(
      "given a vacancy of the employer, when getVacancy then the repository is queried with the"
          + " vacancy id and the employer id")
  void givenVacancyOfEmployerWhenGetVacancyThenRepositoryQueriedWithVacancyIdAndEmployerId() {
    var vacancy = VacancyFactory.getFilledCoreVacancy().build();
    when(vacancyRepository.findByIdAndEmployerId(vacancy.getId(), EMPLOYER_ID))
        .thenReturn(Optional.of(vacancy));

    service.getVacancy(EMPLOYER_ID, vacancy.getId());

    verify(vacancyRepository).findByIdAndEmployerId(vacancy.getId(), EMPLOYER_ID);
  }

  @Test
  @DisplayName("given no vacancy of the employer, when getVacancy then throws not found")
  void givenNoVacancyOfEmployerWhenGetVacancyThenThrowsNotFound() {
    var vacancyId = UUID.randomUUID();
    when(vacancyRepository.findByIdAndEmployerId(vacancyId, EMPLOYER_ID))
        .thenReturn(Optional.empty());

    assertThrows(VacancyNotFoundException.class, () -> service.getVacancy(EMPLOYER_ID, vacancyId));
  }
}
