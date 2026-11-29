package eu.taldo.api.adapter.in.rest.vacancy.exception;

import eu.taldo.api.shared.exception.BaseException;

/**
 * Thrown by {@code ListRequestMapper} when a sort field or direction is not one the contract lists:
 * the generated API takes them as plain strings, so the schema's enum is not enforced before.
 */
public class InvalidVacancyListRequestException extends BaseException {

  /** The constructor MapStruct calls for an unexpected value; the message names the value. */
  public InvalidVacancyListRequestException(String message) {
    super(message);
  }
}
