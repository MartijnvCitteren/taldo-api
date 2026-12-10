package eu.taldo.api.application.service.employer;

import eu.taldo.api.application.port.in.employer.UpdateEmployerUseCase;
import eu.taldo.api.application.port.in.employer.command.UpdateEmployerCommand;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.application.port.out.identity.UserRepository;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.WebsiteProfileRequested;
import eu.taldo.api.domain.employer.exception.NotEmployerAdminException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes the parts of an employer its admin sent and leaves the rest as it is, recording the admin
 * as the last one to modify it.
 *
 * <p>When the links are sent, the website profile follows the website: a new or failed website gets
 * a new {@code PENDING} profile, which {@code WebsiteProfileRequestedListener} completes after this
 * transaction commits; a cleared website loses its profile. The same website again keeps the
 * profile it has, so resending a form costs no AI calls.
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class UpdateEmployerService implements UpdateEmployerUseCase {
  private final UserRepository userRepository;
  private final EmployerRepository employerRepository;
  private final WebsiteProfileRepository websiteProfileRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;

  @Override
  @Transactional
  public Employer updateEmployer(UpdateEmployerCommand command) {
    requireEmployerAdmin(command.userId(), command.employerId());
    var employer = getEmployer(command.employerId());
    var changes = command.changes();
    if (changes.isEmpty()) {
      return employer;
    }

    var now = LocalDateTime.now(clock);
    employer.change(changes, command.userId(), now);
    employerRepository.save(employer);
    log.info("Employer is updated: {}", employer);

    if (changes.links() != null) {
      followWebsite(employer, now);
    }
    return employer;
  }

  /** The acting user comes from our own data, so a missing user is our bug. */
  private void requireEmployerAdmin(UUID userId, UUID employerId) {
    var user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new IllegalStateException("User " + userId + " does not exist"));
    if (!user.isEmployerAdmin() || !user.getEmployerId().equals(employerId)) {
      throw new NotEmployerAdminException(userId, employerId);
    }
  }

  private Employer getEmployer(UUID employerId) {
    return employerRepository
        .findById(employerId)
        .orElseThrow(() -> new IllegalStateException("Employer " + employerId + " does not exist"));
  }

  private void followWebsite(Employer employer, LocalDateTime now) {
    var website = employer.getWebsite();
    if (website == null) {
      websiteProfileRepository.deleteByEmployerId(employer.getId());
      return;
    }
    var outdated =
        websiteProfileRepository
            .findByEmployerId(employer.getId())
            .map(profile -> profile.isOutdatedFor(website, now))
            .orElse(true);
    if (outdated) {
      requestWebsiteProfile(employer.getId(), website, now);
    }
  }

  private void requestWebsiteProfile(UUID employerId, String website, LocalDateTime now) {
    websiteProfileRepository.deleteByEmployerId(employerId);
    var pendingProfile = WebsiteProfile.request(employerId, website, now);
    websiteProfileRepository.save(pendingProfile);
    eventPublisher.publishEvent(new WebsiteProfileRequested(pendingProfile.getId()));
    log.info("Website profile is requested: {}", pendingProfile);
  }
}
