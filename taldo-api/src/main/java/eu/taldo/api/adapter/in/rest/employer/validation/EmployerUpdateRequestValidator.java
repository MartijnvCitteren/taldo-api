package eu.taldo.api.adapter.in.rest.employer.validation;

import eu.taldo.api.adapter.in.rest.employer.exception.InvalidEmployerUpdateRequestException;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerUpdateRequest;
import eu.taldo.api.shared.validation.TextContentRules;
import org.springframework.stereotype.Component;

/**
 * Applies the contract's plain-text rule to the employer's description: no raw HTML, script-like
 * tags or control characters other than newline, carriage return and tab. The description is
 * background for AI vacancy texts, so this also keeps markup out of those prompts. Presence, length
 * and the patterns of the other fields come from the contract (bean validation, which runs first).
 */
@Component
public class EmployerUpdateRequestValidator {
  private static final String DESCRIPTION = "description";

  /**
   * Validates the description, when one is sent.
   *
   * @throws InvalidEmployerUpdateRequestException when the description breaks the rule
   */
  public void validate(EmployerUpdateRequest request) {
    var description = request.getDescription();
    if (description == null) {
      return;
    }
    if (TextContentRules.containsRawTag(description)) {
      throw new InvalidEmployerUpdateRequestException(
          DESCRIPTION, "description must not contain raw HTML or script-like tags");
    }
    if (TextContentRules.containsDisallowedControlCharacter(description)) {
      throw new InvalidEmployerUpdateRequestException(
          DESCRIPTION, "description must not contain disallowed control characters");
    }
  }
}
