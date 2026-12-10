package eu.taldo.api.application.port.in.employer.command;

import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import java.util.UUID;

/**
 * A user's change to their employer.
 *
 * @param userId the user who makes the change; must be an admin of the employer
 * @param employerId the user's employer
 * @param changes what to change; a part that is {@code null} stays as it is
 */
public record UpdateEmployerCommand(UUID userId, UUID employerId, EmployerChanges changes) {

  /** Redacted to the ids: the description is long. */
  @Override
  public String toString() {
    return "UpdateEmployerCommand[userId=" + userId + ", employerId=" + employerId + "]";
  }
}
