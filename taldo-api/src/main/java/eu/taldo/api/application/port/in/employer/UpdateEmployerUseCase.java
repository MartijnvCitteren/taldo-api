package eu.taldo.api.application.port.in.employer;

import eu.taldo.api.application.port.in.employer.command.UpdateEmployerCommand;
import eu.taldo.api.domain.employer.Employer;

public interface UpdateEmployerUseCase {

  /**
   * Changes the employer and, when its website changed, starts a new website profile.
   *
   * @return the employer after the change
   * @throws eu.taldo.api.domain.employer.exception.NotEmployerAdminException when the user is not
   *     an admin of the employer
   * @throws eu.taldo.api.application.exception.EmployerModifiedConcurrentlyException when someone
   *     else changed the employer in the meantime
   */
  Employer updateEmployer(UpdateEmployerCommand command);
}
