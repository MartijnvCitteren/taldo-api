package eu.taldo.api.domain.employer.exception;

import eu.taldo.api.shared.exception.BaseException;
import java.util.UUID;

/** A user tried to change an employer they are not an admin of. Nothing has changed. */
public class NotEmployerAdminException extends BaseException {

  /**
   * @param userId the user who tried
   * @param employerId the employer they tried to change
   */
  public NotEmployerAdminException(UUID userId, UUID employerId) {
    super("User " + userId + " is not an admin of employer " + employerId);
  }
}
