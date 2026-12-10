package eu.taldo.api.application.service.identity;

import eu.taldo.api.application.port.in.identity.OnboardUserUseCase;
import eu.taldo.api.application.port.in.identity.command.OnboardUserCommand;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.application.port.out.identity.IdentityProfile;
import eu.taldo.api.application.port.out.identity.IdentityProvider;
import eu.taldo.api.application.port.out.identity.PublicEmailDomains;
import eu.taldo.api.application.port.out.identity.UserRepository;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.identity.User;
import eu.taldo.api.domain.identity.exception.OnboardingNotAllowedException;
import eu.taldo.api.domain.identity.exception.UserAlreadyOnboardedException;
import eu.taldo.api.domain.identity.valueobject.UserStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Onboards a logged-in account (ADR 0006, sections 2 and 7): the e-mail domain of its verified
 * profile decides the employer, the first user of a domain creates it and becomes its owner, later
 * users join as members pending approval.
 *
 * <p>The identity provider and our database cannot share a transaction, so onboarding is built to
 * be repeated until it is complete: the user, the link between employer and organization, and an
 * owner's organization membership. Each step that is done is saved before the next one calls the
 * identity provider, and a repeat skips it. No transaction is open during an identity-provider
 * call.
 *
 * <p>Only verified work addresses onboard. The identity provider already refuses public mail
 * domains (ADR 0006, section 3); checking again here means one mistake in its configuration does
 * not let such an address create or join an employer.
 */
@Service
@Log4j2
@RequiredArgsConstructor
public class OnboardUserService implements OnboardUserUseCase {
  private final UserRepository userRepository;
  private final EmployerRepository employerRepository;
  private final IdentityProvider identityProvider;
  private final PublicEmailDomains publicEmailDomains;
  private final TransactionOperations transactions;
  private final Clock clock;

  @Override
  public UserStatus onboard(OnboardUserCommand command) {
    var existingUser = userRepository.findBySubject(command.subject());
    if (existingUser.isPresent() && isComplete(existingUser.get())) {
      throw new UserAlreadyOnboardedException();
    }
    var user = existingUser.orElseGet(() -> createUser(command));
    var employer = linkOrganization(getEmployer(user), user);
    addToOrganization(user, employer);
    log.info("User is onboarded: {}", user);
    return user.getStatus();
  }

  private boolean isComplete(User user) {
    return getEmployer(user).isLinkedToOrganization() && !user.needsOrganizationMembership();
  }

  private User createUser(OnboardUserCommand command) {
    var profile = identityProvider.getProfile(command.subject());
    checkMayOnboard(profile);
    return Objects.requireNonNull(
        transactions.execute(status -> saveEmployerAndUser(command, profile)));
  }

  private void checkMayOnboard(IdentityProfile profile) {
    if (!profile.emailVerified()) {
      throw new OnboardingNotAllowedException("the e-mail address is not verified");
    }
    if (publicEmailDomains.contains(profile.email().domain())) {
      throw new OnboardingNotAllowedException("the e-mail address is on a public mail domain");
    }
  }

  /** One transaction, so a founder is never saved without their employer or the other way round. */
  private User saveEmployerAndUser(OnboardUserCommand command, IdentityProfile profile) {
    var now = LocalDateTime.now(clock);
    var userId = User.newId();
    var domain = profile.email().domain();
    var existingEmployer = employerRepository.findByEmailDomain(domain);
    var employer = existingEmployer.orElseGet(() -> Employer.create(domain, userId, now));
    if (existingEmployer.isEmpty()) {
      employerRepository.save(employer);
    }
    var user =
        User.create(
            userId,
            command.subject(),
            profile.firstName(),
            profile.lastName(),
            profile.email(),
            command.jobRole(),
            employer.getId(),
            existingEmployer.isPresent(),
            now);
    userRepository.save(user);
    return user;
  }

  private Employer getEmployer(User user) {
    return employerRepository.findById(user.getEmployerId()).orElseThrow();
  }

  /**
   * Belongs to the employer, not to its founder: if the founder's onboarding stopped before this
   * step and a colleague onboards first, the colleague's request links it.
   */
  private Employer linkOrganization(Employer employer, User user) {
    if (employer.isLinkedToOrganization()) {
      return employer;
    }
    var organizationId =
        identityProvider.findOrCreateOrganization(employer.getEmailDomain(), employer.getId());
    employer.linkOrganization(organizationId, user.getId(), LocalDateTime.now(clock));
    employerRepository.save(employer);
    return employer;
  }

  /** Only an owner; a member joins the organization when the owner approves them. */
  private void addToOrganization(User user, Employer employer) {
    if (!user.needsOrganizationMembership()) {
      return;
    }
    identityProvider.addOrganizationMember(employer.getOrganizationId(), user.getSubject());
    user.markOrganizationMember(LocalDateTime.now(clock));
    userRepository.save(user);
  }
}
