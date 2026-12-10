package eu.taldo.api.application.exception;

import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.shared.exception.BaseException;
import java.util.UUID;

/**
 * Thrown by {@link WebsiteProfileRepository#save} when the profile was replaced or removed after it
 * was loaded, because the employer's website changed in the meantime. Its result is stale and must
 * not be saved.
 */
public class WebsiteProfileReplacedException extends BaseException {

  /**
   * @param id the id of the profile that no longer exists in the stored form
   */
  public WebsiteProfileReplacedException(UUID id) {
    super("Website profile was replaced: " + id);
  }
}
