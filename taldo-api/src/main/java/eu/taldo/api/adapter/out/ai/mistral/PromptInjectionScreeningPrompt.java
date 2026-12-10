package eu.taldo.api.adapter.out.ai.mistral;

import java.util.Map;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The versioned prompt for screening untrusted text for prompt injection, rendered from the
 * classpath templates under {@code prompt/injection-screening/}. Versioned and changed like {@code
 * VacancyDescriptionPrompt}: a change bumps {@link #VERSION} and adds a changelog line to the
 * templates' header comment, which the model never sees.
 */
@Component
class PromptInjectionScreeningPrompt {

  static final String VERSION = "injection-screening/V1.0.0";

  private final PromptTemplate systemTemplate = load("system.st");
  private final PromptTemplate userTemplate = load("user.st");

  /**
   * @param canary a token unique to this call; seeing it in the output means the model leaked its
   *     instructions
   */
  String system(String canary) {
    return systemTemplate.render(Map.of("canary", canary)).strip();
  }

  String user(String untrustedText) {
    return userTemplate.render(Map.of("text", PromptDelimiters.strip(untrustedText))).strip();
  }

  private static PromptTemplate load(String fileName) {
    var resource = new ClassPathResource("prompt/injection-screening/" + fileName);
    return PromptTemplate.builder().resource(resource).build();
  }
}
