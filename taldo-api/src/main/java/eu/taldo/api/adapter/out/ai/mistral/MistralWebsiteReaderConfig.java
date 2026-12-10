package eu.taldo.api.adapter.out.ai.mistral;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Wires {@link MistralWebsiteReader} with a {@link RestClient} for Mistral's Conversations API. It
 * shares Spring AI's Mistral settings (base URL, API key, model), so there is one place to point
 * Taldo at Mistral and tests reach the same WireMock.
 *
 * <p>Its own timeouts: a conversation in which the model searches the web takes longer than one
 * chat completion, so the 15-second read timeout of {@code spring.http.clients} does not fit.
 */
@Configuration
class MistralWebsiteReaderConfig {
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(60);

  @Bean
  MistralWebsiteReader mistralWebsiteReader(
      RestClient.Builder restClientBuilder,
      WebsiteReadingPrompt prompt,
      @Value("${spring.ai.mistralai.chat.base-url:https://api.mistral.ai}") String baseUrl,
      @Value("${spring.ai.mistralai.api-key}") String apiKey,
      @Value("${spring.ai.mistralai.chat.model}") String model) {
    var requestFactory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requestFactory.setReadTimeout(READ_TIMEOUT);
    var restClient =
        restClientBuilder
            .clone()
            .baseUrl(baseUrl)
            .requestFactory(requestFactory)
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
            .build();
    return new MistralWebsiteReader(restClient, prompt, model);
  }
}
