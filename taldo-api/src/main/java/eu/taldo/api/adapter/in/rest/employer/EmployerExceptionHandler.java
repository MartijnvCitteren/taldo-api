package eu.taldo.api.adapter.in.rest.employer;

import eu.taldo.api.adapter.in.rest.employer.exception.InvalidEmployerUpdateRequestException;
import eu.taldo.api.application.exception.EmployerModifiedConcurrentlyException;
import eu.taldo.api.domain.employer.exception.NotEmployerAdminException;
import eu.taldo.api.shared.Constants;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetails;
import eu.taldo.api.vacancy.adapter.in.web.contract.ProblemDetailsErrorsInner;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import lombok.extern.log4j.Log4j2;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Translates employer exceptions into the {@code ProblemDetails} representation of the contract
 * (the problem model generated from the vacancy contract, like the identity handler). One exception
 * per response, with fixed texts: what exactly happened is logged, not shown.
 *
 * <p>Ordered at highest precedence so it is consulted before {@code GlobalExceptionHandler}'s
 * catch-all, which would otherwise turn these into a 500.
 */
@Log4j2
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EmployerExceptionHandler {

  @ExceptionHandler(NotEmployerAdminException.class)
  ResponseEntity<ProblemDetails> handleNotEmployerAdminException(
      NotEmployerAdminException ex, HttpServletRequest request) {
    log.warn(ex.getMessage());
    return respond(
        HttpStatus.FORBIDDEN,
        problem(
            HttpStatus.FORBIDDEN,
            Constants.NOT_EMPLOYER_ADMIN_TITLE,
            Constants.NOT_EMPLOYER_ADMIN_DETAIL,
            request));
  }

  @ExceptionHandler(EmployerModifiedConcurrentlyException.class)
  ResponseEntity<ProblemDetails> handleEmployerModifiedConcurrentlyException(
      EmployerModifiedConcurrentlyException ex, HttpServletRequest request) {
    return respond(
        HttpStatus.CONFLICT,
        problem(
            HttpStatus.CONFLICT,
            Constants.EMPLOYER_MODIFIED_CONCURRENTLY_TITLE,
            Constants.EMPLOYER_MODIFIED_CONCURRENTLY_DETAIL,
            request));
  }

  /** Same shape as a bean-validation failure: the field is named, its value is not echoed. */
  @ExceptionHandler(InvalidEmployerUpdateRequestException.class)
  ResponseEntity<ProblemDetails> handleInvalidEmployerUpdateRequestException(
      InvalidEmployerUpdateRequestException ex, HttpServletRequest request) {
    var problemDetails =
        problem(
            HttpStatus.BAD_REQUEST,
            Constants.VALIDATION_FAILED_TITLE,
            Constants.VALIDATION_FAILED_DETAIL,
            request);
    problemDetails.setErrors(
        List.of(new ProblemDetailsErrorsInner(ex.getField(), ex.getMessage())));
    return respond(HttpStatus.BAD_REQUEST, problemDetails);
  }

  private static ProblemDetails problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    var problemDetails = new ProblemDetails(title, status.value());
    problemDetails.setDetail(detail);
    problemDetails.setInstance(URI.create(request.getRequestURI()));
    return problemDetails;
  }

  private static ResponseEntity<ProblemDetails> respond(
      HttpStatus status, ProblemDetails problemDetails) {
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problemDetails);
  }
}
