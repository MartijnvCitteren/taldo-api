package eu.taldo.api.application.service.vacancy;

import static eu.taldo.api.testSupport.VacancyFactory.EMPLOYER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.port.out.vacancy.VacancyRepository;
import eu.taldo.api.domain.vacancy.exception.IllegalVacancyTransitionException;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.domain.vacancy.valueobject.VacancyStatus;
import eu.taldo.api.domain.vacancy.valueobject.VacancyTransition;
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
class TransitionVacancyServiceTest {

  @Mock private VacancyRepository vacancyRepository;

  @InjectMocks private TransitionVacancyService service;

  @Test
  @DisplayName("given a draft of the employer, when published then it is saved as published")
  void givenDraftOfEmployerWhenPublishedThenSavedAsPublished() {
    var vacancy = VacancyFactory.getFilledCoreVacancy().build();
    when(vacancyRepository.findByIdAndEmployerId(vacancy.getId(), EMPLOYER_ID))
        .thenReturn(Optional.of(vacancy));

    var result = service.transitionVacancy(EMPLOYER_ID, vacancy.getId(), VacancyTransition.PUBLISH);

    assertEquals(VacancyStatus.PUBLISHED, result.getStatus());
    verify(vacancyRepository).save(vacancy);
  }

  @Test
  @DisplayName("given an illegal transition, when transitioned then throws and nothing is saved")
  void givenIllegalTransitionWhenTransitionedThenThrowsAndNothingSaved() {
    var vacancy = VacancyFactory.getFilledCoreVacancy().build();
    var vacancyId = vacancy.getId();
    when(vacancyRepository.findByIdAndEmployerId(vacancyId, EMPLOYER_ID))
        .thenReturn(Optional.of(vacancy));

    assertThrows(
        IllegalVacancyTransitionException.class,
        () -> service.transitionVacancy(EMPLOYER_ID, vacancyId, VacancyTransition.FILL));
    verify(vacancyRepository, never()).save(any());
  }

  @Test
  @DisplayName("given no vacancy of the employer, when transitioned then throws not found")
  void givenNoVacancyOfEmployerWhenTransitionedThenThrowsNotFound() {
    var vacancyId = UUID.randomUUID();
    when(vacancyRepository.findByIdAndEmployerId(vacancyId, EMPLOYER_ID))
        .thenReturn(Optional.empty());

    assertThrows(
        VacancyNotFoundException.class,
        () -> service.transitionVacancy(EMPLOYER_ID, vacancyId, VacancyTransition.PUBLISH));
  }
}
