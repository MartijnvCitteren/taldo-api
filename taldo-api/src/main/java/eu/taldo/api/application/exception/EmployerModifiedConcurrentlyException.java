package eu.taldo.api.application.exception;

import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.shared.exception.BaseException;
import java.util.UUID;

/**
 * Thrown by {@link EmployerRepository#save} when the employer was changed by someone else after it
 * was loaded. Saving anyway would silently undo their change, so the user has to reload and try
 * again.
 */
public class EmployerModifiedConcurrentlyException extends BaseException {

  /**
   * @param id the id of the employer that was changed in the meantime
   */
  public EmployerModifiedConcurrentlyException(UUID id) {
    super("Employer was modified concurrently: " + id);
  }
}
