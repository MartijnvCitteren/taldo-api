package eu.taldo.api.shared;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class Constants {
  public static final String AMS_TIME_ZONE_ID = "Europe/Amsterdam";

  public static final String VALIDATION_FAILED_TITLE = "Validation failed";
  public static final String VALIDATION_FAILED_DETAIL =
      "The request failed validation on one or more fields, see 'errors' for details.";
  public static final String INVALID_QUERY_PARAMETER_DETAIL =
      "A query parameter has a value the contract does not allow.";
  public static final String UNREADABLE_REQUEST_DETAIL =
      "The request body is not valid JSON or contains a value the contract does not allow.";
  public static final String UNSUPPORTED_MEDIA_TYPE_TITLE = "Unsupported media type";
  public static final String UNSUPPORTED_MEDIA_TYPE_DETAIL =
      "The request body has a content type this operation does not accept, see the 'Accept'"
          + " header for the content types it does.";
  public static final String NOT_FOUND_TITLE = "Not found";
  public static final String VACANCY_MODIFIED_CONCURRENTLY_TITLE = "Vacancy changed";
  public static final String VACANCY_MODIFIED_CONCURRENTLY_DETAIL =
      "The vacancy was changed by someone else in the meantime. Reload it and make your change"
          + " again.";
  public static final String EMPLOYER_MODIFIED_CONCURRENTLY_TITLE = "Employer changed";
  public static final String EMPLOYER_MODIFIED_CONCURRENTLY_DETAIL =
      "The employer was changed by someone else in the meantime. Reload it and make your change"
          + " again.";
  public static final String NOT_EMPLOYER_ADMIN_TITLE = "Not an employer admin";
  public static final String NOT_EMPLOYER_ADMIN_DETAIL =
      "Only an admin of your employer can change it. Nothing has changed.";
  public static final String ILLEGAL_TRANSITION_TITLE = "Status change not allowed";
  public static final String ILLEGAL_TRANSITION_DETAIL =
      "The vacancy cannot make this status change from its current status. Reload it to see its"
          + " current status.";
  public static final String NOT_IMPLEMENTED_TITLE = "Not implemented";
  public static final String GENERATION_FAILED_TITLE = "Description generation failed";
  public static final String GENERATION_REJECTED_DETAIL =
      "The answers were not recognised as a description of this job. Adjust them and start a new"
          + " generation.";
  public static final String GENERATION_FAILED_DETAIL =
      "The description could not be generated. Start a new generation.";
  public static final String GENERATION_UNAVAILABLE_TITLE = "Description generation unavailable";
  public static final String GENERATION_UNAVAILABLE_DETAIL =
      "AI description generation is not available right now. Write the description yourself or"
          + " try again later.";
  public static final String ONBOARDING_NOT_ALLOWED_TITLE = "Onboarding not allowed";
  public static final String ONBOARDING_NOT_ALLOWED_DETAIL =
      "Only a verified work e-mail address can create or join an employer in Taldo.";
  public static final String ALREADY_ONBOARDED_TITLE = "Already onboarded";
  public static final String ALREADY_ONBOARDED_DETAIL = "This account has already been onboarded.";
  public static final String NOT_ONBOARDED_TITLE = "Not onboarded";
  public static final String NOT_ONBOARDED_DETAIL =
      "This account has no Taldo user yet. Complete the onboarding first.";
  public static final String IDENTITY_PROVIDER_UNAVAILABLE_TITLE = "Identity provider unavailable";
  public static final String IDENTITY_PROVIDER_UNAVAILABLE_DETAIL =
      "The identity provider is not available right now. Try again later.";
  public static final String NO_TOKEN_CHALLENGE = "Bearer";
  public static final String REJECTED_TOKEN_CHALLENGE = "Bearer error=\"invalid_token\"";
  public static final String UNAUTHORIZED_TITLE = "Unauthorized";
  public static final String UNAUTHORIZED_DETAIL = "No valid access token. Log in again.";
  public static final String EMPLOYER_ACCESS_DENIED_TITLE = "No access to employer data";
  public static final String EMPLOYER_ACCESS_DENIED_DETAIL =
      "This account has no access to employer data yet. Complete the onboarding, or wait until the"
          + " owner of your employer approves you.";
  public static final String INTERNAL_SERVER_ERROR_TITLE = "Internal server error";
  public static final String INTERNAL_SERVER_ERROR_DETAIL =
      "An unexpected error occurred while processing the request";
}
