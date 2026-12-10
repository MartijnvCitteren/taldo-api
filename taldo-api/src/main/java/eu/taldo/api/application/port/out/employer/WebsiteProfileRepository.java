package eu.taldo.api.application.port.out.employer;

import eu.taldo.api.domain.employer.WebsiteProfile;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteProfileRepository {

  /**
   * Saves a new profile, or the outcome of a loaded one.
   *
   * @throws eu.taldo.api.application.exception.WebsiteProfileReplacedException when a loaded
   *     profile was removed or changed in the meantime
   */
  void save(WebsiteProfile profile);

  Optional<WebsiteProfile> findById(UUID id);

  /** The employer's profile; an employer has at most one. */
  Optional<WebsiteProfile> findByEmployerId(UUID employerId);

  /** Removes the employer's profile at once, so a new one can be saved in the same transaction. */
  void deleteByEmployerId(UUID employerId);
}
