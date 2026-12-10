package eu.taldo.api.application.port.out.employer;

/**
 * Screens untrusted text, such as a fetched web page, for instructions aimed at an AI model before
 * that text goes into a prompt. A separate check from the model that uses the text: it has one
 * narrow task, cannot produce content and only answers yes or no, so an attack has to fool two
 * models instead of one.
 */
public interface PromptInjectionDetector {

  /** Never throws: a failed screening is {@link Screening#NOT_SCREENED}. */
  Screening screen(String untrustedText);

  /** The outcome of one screening. */
  enum Screening {
    /** No instructions aimed at an AI were found. */
    CLEAN,
    /** The text contains instructions aimed at an AI. */
    INJECTION_SUSPECTED,
    /** The screening failed; the caller must treat the text as unsafe. */
    NOT_SCREENED
  }
}
