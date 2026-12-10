package eu.taldo.api.application.service.employer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FindWebsiteProfileServiceTest {
  private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 10, 12, 0);
  private static final UUID EMPLOYER_ID = UUID.randomUUID();

  @Mock private WebsiteProfileRepository websiteProfileRepository;

  @Test
  @DisplayName("given a pending profile within its deadline, when found then it is still pending")
  void givenPendingProfileWithinDeadlineWhenFoundThenPending() {
    givenPendingProfile();

    var result = serviceAt(REQUESTED_AT.plusMinutes(1)).findWebsiteProfile(EMPLOYER_ID);

    assertEquals(WebsiteProfileStatus.PENDING, result.orElseThrow().getStatus());
  }

  @Test
  @DisplayName("given a pending profile past its deadline, when found then it is reported failed")
  void givenPendingProfilePastDeadlineWhenFoundThenReportedFailed() {
    givenPendingProfile();

    var result = serviceAt(REQUESTED_AT.plusMinutes(5)).findWebsiteProfile(EMPLOYER_ID);

    assertEquals(WebsiteProfileStatus.FAILED, result.orElseThrow().getStatus());
    assertEquals(WebsiteProfileFailureReason.TIMEOUT, result.orElseThrow().getFailureReason());
  }

  @Test
  @DisplayName("given no profile, when found then empty")
  void givenNoProfileWhenFoundThenEmpty() {
    when(websiteProfileRepository.findByEmployerId(EMPLOYER_ID)).thenReturn(Optional.empty());

    assertTrue(serviceAt(REQUESTED_AT).findWebsiteProfile(EMPLOYER_ID).isEmpty());
  }

  private void givenPendingProfile() {
    when(websiteProfileRepository.findByEmployerId(EMPLOYER_ID))
        .thenReturn(
            Optional.of(WebsiteProfile.request(EMPLOYER_ID, "https://www.acme.nl", REQUESTED_AT)));
  }

  private FindWebsiteProfileService serviceAt(LocalDateTime now) {
    var clock = Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    return new FindWebsiteProfileService(websiteProfileRepository, clock);
  }
}
