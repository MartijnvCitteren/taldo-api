package eu.taldo.api.application.service.employer;

import eu.taldo.api.application.port.in.employer.FindWebsiteProfileUseCase;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileFailureReason;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Finds the employer's website profile. A {@code PENDING} profile past its deadline is reported as
 * {@code FAILED}: the work on it was lost and nobody will finish it. Only the copy that is returned
 * changes; the stored row stays {@code PENDING} until the website is sent again, which replaces it.
 */
@Service
@RequiredArgsConstructor
public class FindWebsiteProfileService implements FindWebsiteProfileUseCase {
  private final WebsiteProfileRepository websiteProfileRepository;
  private final Clock clock;

  @Override
  public Optional<WebsiteProfile> findWebsiteProfile(UUID employerId) {
    var now = LocalDateTime.now(clock);
    return websiteProfileRepository
        .findByEmployerId(employerId)
        .map(profile -> reportTimeout(profile, now));
  }

  private static WebsiteProfile reportTimeout(WebsiteProfile profile, LocalDateTime now) {
    if (profile.isTimedOutAt(now)) {
      profile.fail(WebsiteProfileFailureReason.TIMEOUT, now);
    }
    return profile;
  }
}
