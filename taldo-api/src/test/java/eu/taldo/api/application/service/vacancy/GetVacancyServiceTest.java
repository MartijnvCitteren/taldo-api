package eu.taldo.api.application.service.vacancy;

import static eu.taldo.api.testSupport.VacancyFactory.COMPANY_ID;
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
      "given a vacancy of the company, when getVacancy then the repository is queried with the"
          + " vacancy id and the company id")
  void givenVacancyOfCompanyWhenGetVacancyThenRepositoryQueriedWithVacancyIdAndCompanyId() {
    var vacancy = VacancyFactory.getFilledCoreVacancy().build();
    when(vacancyRepository.findByIdAndCompanyId(vacancy.getId(), COMPANY_ID))
        .thenReturn(Optional.of(vacancy));

    service.getVacancy(COMPANY_ID, vacancy.getId());

    verify(vacancyRepository).findByIdAndCompanyId(vacancy.getId(), COMPANY_ID);
  }

  @Test
  @DisplayName("given no vacancy of the company, when getVacancy then throws not found")
  void givenNoVacancyOfCompanyWhenGetVacancyThenThrowsNotFound() {
    var vacancyId = UUID.randomUUID();
    when(vacancyRepository.findByIdAndCompanyId(vacancyId, COMPANY_ID))
        .thenReturn(Optional.empty());

    assertThrows(VacancyNotFoundException.class, () -> service.getVacancy(COMPANY_ID, vacancyId));
  }
}
