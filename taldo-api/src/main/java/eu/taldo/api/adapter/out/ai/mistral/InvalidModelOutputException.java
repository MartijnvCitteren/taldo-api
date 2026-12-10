package eu.taldo.api.adapter.out.ai.mistral;

import eu.taldo.api.shared.exception.BaseException;

/**
 * The model's answer cannot be used. Internal to the Mistral adapters: each turns it into its own
 * failure outcome, so it never leaves this package.
 */
class InvalidModelOutputException extends BaseException {

  /**
   * @param problem what is wrong with the answer; never contains the answer itself
   */
  InvalidModelOutputException(String problem) {
    super("Model output " + problem);
  }
}
