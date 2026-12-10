package eu.taldo.api.application.service.employer;

import eu.taldo.api.application.port.in.employer.CompleteWebsiteProfileUseCase;
import eu.taldo.api.domain.employer.WebsiteProfileRequested;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Hands a requested website profile to a background thread once the employer's change has
 * committed, so the {@code PATCH} does not wait for the website and the AI provider, and a
 * rolled-back change never fetches a website or calls the provider. Runs on virtual threads, like
 * the vacancy description generation.
 */
@Component
@RequiredArgsConstructor
public class WebsiteProfileRequestedListener {
  private final CompleteWebsiteProfileUseCase completeWebsiteProfileUseCase;

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onWebsiteProfileRequested(WebsiteProfileRequested event) {
    completeWebsiteProfileUseCase.complete(event.profileId());
  }
}
