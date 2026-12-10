package eu.taldo.api.application.service.employer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.exception.WebsiteProfileReplacedException;
import eu.taldo.api.application.exception.WebsiteUnreadableException;
import eu.taldo.api.application.port.out.employer.PromptInjectionDetector;
import eu.taldo.api.application.port.out.employer.PromptInjectionDetector.Screening;
import eu.taldo.api.application.port.out.employer.WebsiteProfileGenerator;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.application.port.out.employer.WebsiteProfileResult;
import eu.taldo.api.application.port.out.employer.WebsiteReader;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CompleteWebsiteProfileServiceTest {
  private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 10, 12, 0);
  private static final Clock CLOCK =
      Clock.fixed(REQUESTED_AT.plusSeconds(30).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
  private static final String WEBSITE = "https://www.acme.nl";
  private static final String NOTES = "Acme stores and delivers goods for web shops.";

  @Mock private WebsiteProfileRepository websiteProfileRepository;
  @Mock private WebsiteReader websiteReader;
  @Mock private PromptInjectionDetector promptInjectionDetector;
  @Mock private WebsiteProfileGenerator websiteProfileGenerator;
  @Spy private Clock clock = CLOCK;

  @InjectMocks private CompleteWebsiteProfileService service;

  private WebsiteProfile profile;

  @BeforeEach
  void setUp() {
    profile = WebsiteProfile.request(UUID.randomUUID(), WEBSITE, REQUESTED_AT);
  }

  @Test
  @DisplayName(
      "given clean website notes, when completed then the generated profile is saved as ready at"
          + " the clock's time")
  void givenCleanNotesWhenCompletedThenProfileSavedAsReady() {
    givenStoredProfile();
    when(websiteReader.readText(WEBSITE)).thenReturn(NOTES);
    when(promptInjectionDetector.screen(NOTES)).thenReturn(Screening.CLEAN);
    when(websiteProfileGenerator.generate(NOTES))
        .thenReturn(new WebsiteProfileResult.Profiled("We deliver.", "Informal.", "m", "v"));

    service.complete(profile.getId());

    verify(websiteProfileRepository).save(profile);
    assertEquals(WebsiteProfileStatus.READY, profile.getStatus());
    assertEquals(LocalDateTime.now(clock), profile.getCompletedAt());
  }

  @ParameterizedTest
  @EnumSource(
      value = Screening.class,
      names = {"INJECTION_SUSPECTED", "NOT_SCREENED"})
  @DisplayName(
      "given notes that are suspicious or could not be screened, when completed then the profile"
          + " fails and the generator is never called")
  void givenSuspiciousOrUnscreenedNotesWhenCompletedThenFailsWithoutGenerator(Screening screening) {
    givenStoredProfile();
    when(websiteReader.readText(WEBSITE)).thenReturn(NOTES);
    when(promptInjectionDetector.screen(NOTES)).thenReturn(screening);

    service.complete(profile.getId());

    verifyNoInteractions(websiteProfileGenerator);
    verify(websiteProfileRepository).save(profile);
    assertEquals(WebsiteProfileFailureReason.INJECTION_SUSPECTED, profile.getFailureReason());
  }

  @Test
  @DisplayName(
      "given an unreadable website, when completed then the profile fails as unreadable and"
          + " nothing is screened")
  void givenUnreadableWebsiteWhenCompletedThenFailsAsUnreadable() {
    givenStoredProfile();
    when(websiteReader.readText(WEBSITE)).thenThrow(new WebsiteUnreadableException("not found"));

    service.complete(profile.getId());

    verifyNoInteractions(promptInjectionDetector, websiteProfileGenerator);
    assertEquals(WebsiteProfileFailureReason.WEBSITE_UNREADABLE, profile.getFailureReason());
  }

  @Test
  @DisplayName("given the reader's provider fails, when completed then a provider error")
  void givenReaderProviderFailsWhenCompletedThenProviderError() {
    givenStoredProfile();
    when(websiteReader.readText(WEBSITE)).thenThrow(new IllegalStateException("503"));

    service.complete(profile.getId());

    verify(websiteProfileRepository).save(profile);
    assertEquals(WebsiteProfileFailureReason.PROVIDER_ERROR, profile.getFailureReason());
  }

  @Test
  @DisplayName("given a profile that was replaced before it started, when completed then nothing")
  void givenProfileReplacedBeforeStartWhenCompletedThenNothing() {
    when(websiteProfileRepository.findById(profile.getId())).thenReturn(Optional.empty());

    service.complete(profile.getId());

    verifyNoInteractions(websiteReader);
    verify(websiteProfileRepository, never()).save(any());
  }

  @Test
  @DisplayName(
      "given a profile that was replaced while it was made, when completed then its result is"
          + " dropped without an error")
  void givenProfileReplacedWhileMadeWhenCompletedThenDropped() {
    givenStoredProfile();
    when(websiteReader.readText(WEBSITE)).thenReturn(NOTES);
    when(promptInjectionDetector.screen(NOTES)).thenReturn(Screening.CLEAN);
    when(websiteProfileGenerator.generate(NOTES))
        .thenReturn(
            new WebsiteProfileResult.Rejected(WebsiteProfileFailureReason.CONTENT_REJECTED));
    doThrow(new WebsiteProfileReplacedException(profile.getId()))
        .when(websiteProfileRepository)
        .save(profile);

    service.complete(profile.getId());

    verify(websiteProfileRepository).save(profile);
  }

  private void givenStoredProfile() {
    when(websiteProfileRepository.findById(profile.getId())).thenReturn(Optional.of(profile));
  }
}
