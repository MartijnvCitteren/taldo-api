package eu.taldo.api.application.port.in.employer;

import eu.taldo.api.domain.employer.WebsiteProfile;
import java.util.Optional;
import java.util.UUID;

public interface FindWebsiteProfileUseCase {

  /**
   * The employer's website profile as the user should see it: a {@code PENDING} one past its
   * deadline is reported as {@code FAILED}. Empty when the employer has no website.
   */
  Optional<WebsiteProfile> findWebsiteProfile(UUID employerId);
}
