package eu.taldo.api.adapter.in.rest.vacancy;

import eu.taldo.api.adapter.in.rest.vacancy.exception.InvalidVacancyDescriptionRequestException;
import eu.taldo.api.adapter.in.rest.vacancy.exception.InvalidVacancyListRequestException;
import eu.taldo.api.adapter.in.rest.vacancy.exception.InvalidVacancyUpdateRequestException;
import eu.taldo.api.application.exception.VacancyModifiedConcurrentlyException;
import eu.taldo.api.domain.vacancy.exception.IllegalVacancyTransitionException;
import eu.taldo.api.domain.vacancy.exception.VacancyNotFoundException;
import eu.taldo.api.shared.Constants;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetails;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetailsErrorsInner;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Translates vacancy-specific exceptions into the {@code ProblemDetails} representation of the API
 * contract.
 *
 * <p>Ordered at highest precedence so it is consulted before {@code GlobalExceptionHandler}'s
 * catch-all {@code Exception} handler: Spring resolves exceptions per advice bean, so without an
 * explicit order the catch-all could shadow these more specific handlers.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class VacancyExceptionHandler {

  /** Turns a lookup of a vacancy that does not exist into an RFC 9457 404 problem response. */
  @ExceptionHandler(VacancyNotFoundException.class)
  ResponseEntity<ProblemDetails> handleVacancyNotFoundException(
      VacancyNotFoundException ex, HttpServletRequest request) {
    var problemDetails =
        new ProblemDetails(Constants.NOT_FOUND_TITLE, HttpStatus.NOT_FOUND.value());
    problemDetails.setDetail(ex.getMessage());
    problemDetails.setInstance(URI.create(request.getRequestURI()));

    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }

  /** Turns a save that lost a version conflict into an RFC 9457 409 problem response. */
  @ExceptionHandler(VacancyModifiedConcurrentlyException.class)
  ResponseEntity<ProblemDetails> handleVacancyModifiedConcurrentlyException(
      VacancyModifiedConcurrentlyException ex, HttpServletRequest request) {
    var problemDetails =
        new ProblemDetails(
            Constants.VACANCY_MODIFIED_CONCURRENTLY_TITLE, HttpStatus.CONFLICT.value());
    problemDetails.setDetail(Constants.VACANCY_MODIFIED_CONCURRENTLY_DETAIL);
    problemDetails.setInstance(URI.create(request.getRequestURI()));

    return ResponseEntity.status(HttpStatus.CONFLICT)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }

  /** Turns a transition that is not legal from the vacancy's status into a 409 problem response. */
  @ExceptionHandler(IllegalVacancyTransitionException.class)
  ResponseEntity<ProblemDetails> handleIllegalVacancyTransitionException(
      IllegalVacancyTransitionException ex, HttpServletRequest request) {
    var problemDetails =
        new ProblemDetails(Constants.ILLEGAL_TRANSITION_TITLE, HttpStatus.CONFLICT.value());
    problemDetails.setDetail(Constants.ILLEGAL_TRANSITION_DETAIL);
    problemDetails.setInstance(URI.create(request.getRequestURI()));

    return ResponseEntity.status(HttpStatus.CONFLICT)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }

  /**
   * Turns a content-safety violation caught by the adapter-level validator into an RFC 9457 400
   * problem response, naming the offending field the same way bean-validation failures do.
   */
  @ExceptionHandler(InvalidVacancyDescriptionRequestException.class)
  ResponseEntity<ProblemDetails> handleInvalidVacancyDescriptionRequestException(
      InvalidVacancyDescriptionRequestException ex, HttpServletRequest request) {
    return validationFailed(ex.getField(), ex.getMessage(), request);
  }

  /**
   * Turns an update that breaks a combined-field contract rule into an RFC 9457 400 problem
   * response, naming the offending field the same way bean-validation failures do.
   */
  @ExceptionHandler(InvalidVacancyUpdateRequestException.class)
  ResponseEntity<ProblemDetails> handleInvalidVacancyUpdateRequestException(
      InvalidVacancyUpdateRequestException ex, HttpServletRequest request) {
    return validationFailed(ex.getField(), ex.getMessage(), request);
  }

  /**
   * Turns a sort field or direction the contract does not list into an RFC 9457 400 problem
   * response. The message names the rejected value, so it is not returned.
   */
  @ExceptionHandler(InvalidVacancyListRequestException.class)
  ResponseEntity<ProblemDetails> handleInvalidVacancyListRequestException(
      InvalidVacancyListRequestException ex, HttpServletRequest request) {
    var problemDetails =
        new ProblemDetails(Constants.VALIDATION_FAILED_TITLE, HttpStatus.BAD_REQUEST.value());
    problemDetails.setDetail(Constants.INVALID_QUERY_PARAMETER_DETAIL);
    problemDetails.setInstance(URI.create(request.getRequestURI()));
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }

  private static ResponseEntity<ProblemDetails> validationFailed(
      String field, String message, HttpServletRequest request) {
    var problemDetails =
        new ProblemDetails(Constants.VALIDATION_FAILED_TITLE, HttpStatus.BAD_REQUEST.value());
    problemDetails.setDetail(Constants.VALIDATION_FAILED_DETAIL);
    problemDetails.setInstance(URI.create(request.getRequestURI()));
    problemDetails.setErrors(List.of(new ProblemDetailsErrorsInner(field, message)));

    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }
}
