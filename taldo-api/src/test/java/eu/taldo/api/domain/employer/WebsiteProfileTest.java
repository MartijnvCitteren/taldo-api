package eu.taldo.api.domain.employer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WebsiteProfileTest {
  private static final UUID EMPLOYER_ID = UUID.randomUUID();
  private static final String WEBSITE = "https://www.acme.nl";
  private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 10, 12, 0);
  private static final LocalDateTime IN_TIME = REQUESTED_AT.plusMinutes(1);
  private static final LocalDateTime PAST_DEADLINE = REQUESTED_AT.plusMinutes(5);

  @Test
  @DisplayName("given a website, when a profile is requested then it is pending for that website")
  void givenWebsiteWhenProfileRequestedThenPendingForThatWebsite() {
    var result = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);

    assertEquals(WebsiteProfileStatus.PENDING, result.getStatus());
    assertEquals(WEBSITE, result.getWebsite());
    assertEquals(EMPLOYER_ID, result.getEmployerId());
  }

  @Test
  @DisplayName(
      "given a pending profile, when completed in time then it is ready with the summary, tone and"
          + " what wrote them")
  void givenPendingProfileWhenCompletedInTimeThenReady() {
    var profile = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);

    profile.complete(
        "We deliver.", "Informal.", "mistral-small-2506", "website-profile/V1.0.0", IN_TIME);

    assertEquals(WebsiteProfileStatus.READY, profile.getStatus());
    assertEquals("We deliver.", profile.getSummary());
    assertEquals("Informal.", profile.getToneOfVoice());
    assertEquals("mistral-small-2506", profile.getModel());
    assertEquals("website-profile/V1.0.0", profile.getPromptVersion());
    assertEquals(IN_TIME, profile.getCompletedAt());
  }

  @Test
  @DisplayName(
      "given a pending profile, when completed past its deadline then it failed as a timeout"
          + " without a summary")
  void givenPendingProfileWhenCompletedPastDeadlineThenTimeout() {
    var profile = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);

    profile.complete("We deliver.", "Informal.", "model", "version", PAST_DEADLINE);

    assertEquals(WebsiteProfileStatus.FAILED, profile.getStatus());
    assertEquals(WebsiteProfileFailureReason.TIMEOUT, profile.getFailureReason());
    assertNull(profile.getSummary());
  }

  @Test
  @DisplayName("given a pending profile, when failed in time then it keeps the given reason")
  void givenPendingProfileWhenFailedInTimeThenKeepsReason() {
    var profile = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);

    profile.fail(WebsiteProfileFailureReason.INJECTION_SUSPECTED, IN_TIME);

    assertEquals(WebsiteProfileStatus.FAILED, profile.getStatus());
    assertEquals(WebsiteProfileFailureReason.INJECTION_SUSPECTED, profile.getFailureReason());
  }

  @Test
  @DisplayName("given a ready profile, when completed again then rejected")
  void givenReadyProfileWhenCompletedAgainThenRejected() {
    var profile = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);
    profile.fail(WebsiteProfileFailureReason.PROVIDER_ERROR, IN_TIME);

    assertThrows(
        IllegalStateException.class,
        () -> profile.fail(WebsiteProfileFailureReason.PROVIDER_ERROR, IN_TIME));
  }

  @Test
  @DisplayName(
      "given a ready or pending profile for a website, when the same website is sent then it is"
          + " not outdated")
  void givenReadyOrPendingProfileWhenSameWebsiteSentThenNotOutdated() {
    var pending = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);
    var ready = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);
    ready.complete("We deliver.", "Informal.", "model", "version", IN_TIME);

    assertFalse(pending.isOutdatedFor(WEBSITE, IN_TIME));
    assertFalse(ready.isOutdatedFor(WEBSITE, PAST_DEADLINE));
  }

  @Test
  @DisplayName(
      "given a profile, when another website is sent, or it failed or timed out, then it is"
          + " outdated")
  void givenProfileWhenOtherWebsiteOrFailedOrTimedOutThenOutdated() {
    var pending = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);
    var failed = WebsiteProfile.request(EMPLOYER_ID, WEBSITE, REQUESTED_AT);
    failed.fail(WebsiteProfileFailureReason.WEBSITE_UNREADABLE, IN_TIME);

    assertTrue(pending.isOutdatedFor("https://www.acme-logistics.nl", IN_TIME));
    assertTrue(pending.isOutdatedFor(WEBSITE, PAST_DEADLINE));
    assertTrue(failed.isOutdatedFor(WEBSITE, IN_TIME));
  }
}
