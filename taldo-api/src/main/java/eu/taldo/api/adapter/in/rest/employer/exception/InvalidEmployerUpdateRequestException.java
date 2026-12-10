package eu.taldo.api.adapter.in.rest.employer.exception;

import eu.taldo.api.shared.exception.BaseException;
import lombok.Getter;

/**
 * Thrown by {@code EmployerUpdateRequestValidator} when a change of the employer breaks a contract
 * rule the schema cannot express. Lives at the adapter edge because it is a request check, not a
 * domain invariant.
 */
@Getter
public class InvalidEmployerUpdateRequestException extends BaseException {
  private final String field;

  /**
   * @param field the path of the field that failed validation
   * @param message human-readable validation failure reason, without the rejected value
   */
  public InvalidEmployerUpdateRequestException(String field, String message) {
    super(message);
    this.field = field;
  }
}
