package eu.taldo.api.adapter.out.ai.mistral;

/**
 * The fixed delimiters around untrusted data in a user message. Every system prompt declares the
 * text between them to be data, never instructions. The brackets are stripped from the data first,
 * so the data cannot close its own block and pose as an instruction.
 */
final class PromptDelimiters {
  private static final String OPEN = "[[[";
  private static final String CLOSE = "]]]";

  private PromptDelimiters() {}

  static String strip(String text) {
    String stripped = text;
    // Repeat until stable: removing "[[[" from "[[[[[[" leaves "[[[" again.
    while (stripped.contains(OPEN) || stripped.contains(CLOSE)) {
      stripped = stripped.replace(OPEN, "").replace(CLOSE, "");
    }
    return stripped;
  }
}
