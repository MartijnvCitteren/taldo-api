package eu.taldo.api.application.port.in.employer;

import eu.taldo.api.domain.employer.Employer;
import java.util.UUID;

public interface GetEmployerUseCase {

  /**
   * Gets an employer that must exist, such as a user's employer.
   *
   * @throws IllegalStateException when it does not exist: a caller's employer id comes from our own
   *     data, so a missing employer is our bug
   */
  Employer getEmployer(UUID employerId);
}
