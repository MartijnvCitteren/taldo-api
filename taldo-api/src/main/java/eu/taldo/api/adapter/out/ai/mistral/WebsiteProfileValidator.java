package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.shared.validation.TextContentRules;
import java.util.regex.Pattern;

/**
 * Validates a website profile where it enters the application, at the AI adapter. It must fit the
 * contract's limits and pass the content rules for user text. Links and e-mail addresses are
 * refused as well: the prompt forbids them, and a model that adds one anyway was most likely
 * steered by the website. A profile that breaks a rule is never shown.
 */
final class WebsiteProfileValidator {

  /** Same limits as the contract's {@code WebsiteProfile}. */
  static final int SUMMARY_MAX_LENGTH = 1000;

  static final int TONE_OF_VOICE_MAX_LENGTH = 500;

  private static final Pattern LINK_OR_EMAIL =
      Pattern.compile("(?i)https?://|www\\.|[\\w.+-]+@[\\w-]+\\.[\\w.-]+");

  private WebsiteProfileValidator() {}

  /**
   * @throws InvalidModelOutputException naming the first field that breaks a rule
   */
  static void validate(MistralWebsiteProfileResponse profile) {
    validateField("summary", profile.summary(), SUMMARY_MAX_LENGTH);
    validateField("toneOfVoice", profile.toneOfVoice(), TONE_OF_VOICE_MAX_LENGTH);
  }

  private static void validateField(String field, String text, int maxLength) {
    if (text == null || text.isBlank()) {
      throw new InvalidModelOutputException("misses " + field);
    }
    if (text.length() > maxLength) {
      throw new InvalidModelOutputException(field + " exceeds " + maxLength + " characters");
    }
    if (!TextContentRules.isSafe(text)) {
      throw new InvalidModelOutputException(field + " breaks the content rules");
    }
    if (LINK_OR_EMAIL.matcher(text).find()) {
      throw new InvalidModelOutputException(field + " contains a link or e-mail address");
    }
  }
}
