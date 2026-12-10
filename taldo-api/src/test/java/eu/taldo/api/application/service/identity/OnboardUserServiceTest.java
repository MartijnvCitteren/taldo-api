package eu.taldo.api.application.service.identity;

import static eu.taldo.api.testSupport.IdentityFactory.EMAIL;
import static eu.taldo.api.testSupport.IdentityFactory.EMAIL_DOMAIN;
import static eu.taldo.api.testSupport.IdentityFactory.FIRST_NAME;
import static eu.taldo.api.testSupport.IdentityFactory.JOB_ROLE;
import static eu.taldo.api.testSupport.IdentityFactory.LAST_NAME;
import static eu.taldo.api.testSupport.IdentityFactory.ORGANIZATION_ID;
import static eu.taldo.api.testSupport.IdentityFactory.SUBJECT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.exception.IdentityProviderUnavailableException;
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
import eu.taldo.api.domain.identity.valueobject.EmailAddress;
import eu.taldo.api.domain.identity.valueobject.Membership;
import eu.taldo.api.domain.identity.valueobject.UserStatus;
import eu.taldo.api.shared.Constants;
import eu.taldo.api.testSupport.IdentityFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionOperations;

@ExtendWith(MockitoExtension.class)
class OnboardUserServiceTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-10-18T10:00:00Z"), ZoneId.of(Constants.AMS_TIME_ZONE_ID));
  private static final OnboardUserCommand COMMAND = new OnboardUserCommand(SUBJECT, JOB_ROLE);
  private static final IdentityProfile VERIFIED_PROFILE =
      new IdentityProfile(FIRST_NAME, LAST_NAME, new EmailAddress(EMAIL), true);

  @Mock private UserRepository userRepository;
  @Mock private EmployerRepository employerRepository;
  @Mock private IdentityProvider identityProvider;
  @Mock private PublicEmailDomains publicEmailDomains;
  @Spy private TransactionOperations transactions = TransactionOperations.withoutTransaction();
  @Spy private Clock clock = CLOCK;

  @InjectMocks private OnboardUserService service;

  @Test
  @DisplayName(
      "given the first account of a domain, when onboarded then the founder and employer are saved"
          + " in one transaction with the verified profile, the employer is linked, and the founder"
          + " joins its organization")
  void givenFirstAccountOfDomainWhenOnboardedThenFounderEmployerAndOrganizationAreSetUp() {
    givenNewAccount(VERIFIED_PROFILE);
    when(employerRepository.findByEmailDomain(EMAIL_DOMAIN)).thenReturn(Optional.empty());
    var savedEmployer = givenEmployerIsReadBackAfterSave();
    when(identityProvider.findOrCreateOrganization(any(), any())).thenReturn(ORGANIZATION_ID);

    var status = service.onboard(COMMAND);

    assertEquals(UserStatus.ACTIVE, status);
    var founder = savedFounder();
    assertEquals(SUBJECT, founder.getSubject());
    assertEquals(VERIFIED_PROFILE.firstName(), founder.getFirstName());
    assertEquals(VERIFIED_PROFILE.email(), founder.getEmail());
    assertEquals(COMMAND.jobRole(), founder.getJobRole());
    assertEquals(Membership.OWNER, founder.getMembership());
    assertEquals(founder.getId(), savedEmployer.getValue().getLastModifiedBy());
    assertEquals(LocalDateTime.now(clock), founder.getCreatedAt());
    verify(identityProvider)
        .findOrCreateOrganization(EMAIL_DOMAIN, savedEmployer.getValue().getId());
    verify(identityProvider).addOrganizationMember(ORGANIZATION_ID, SUBJECT);
    assertEquals(ORGANIZATION_ID, savedEmployer.getValue().getOrganizationId());
    verify(transactions).execute(any());
  }

  @Test
  @DisplayName(
      "given a domain whose employer is linked, when onboarded then the account joins as member"
          + " pending approval and nothing is asked of the identity provider but the profile")
  void givenDomainWhoseEmployerIsLinkedWhenOnboardedThenMemberPendingApproval() {
    var employer = IdentityFactory.linkedEmployer();
    givenNewAccount(VERIFIED_PROFILE);
    when(employerRepository.findByEmailDomain(EMAIL_DOMAIN)).thenReturn(Optional.of(employer));
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));

    var status = service.onboard(COMMAND);

    assertEquals(UserStatus.PENDING_APPROVAL, status);
    verify(employerRepository, never()).save(any());
    verify(identityProvider, never()).findOrCreateOrganization(any(), any());
    verify(identityProvider, never()).addOrganizationMember(any(), any());
  }

  @Test
  @DisplayName("given an onboarded account, when onboarded again then refused and nothing changes")
  void givenOnboardedAccountWhenOnboardedAgainThenRefusedAndNothingChanges() {
    var employer = IdentityFactory.linkedEmployer();
    var owner = IdentityFactory.organizationMemberOwner(employer.getId());
    when(userRepository.findBySubject(SUBJECT)).thenReturn(Optional.of(owner));
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));

    assertThrows(UserAlreadyOnboardedException.class, () -> service.onboard(COMMAND));

    verify(identityProvider, never()).getProfile(anyString());
    verify(userRepository, never()).save(any());
  }

  @Test
  @DisplayName(
      "given an owner whose employer was not linked yet, when onboarded again then it finishes"
          + " without fetching the profile again")
  void givenOwnerWhoseEmployerWasNotLinkedWhenOnboardedAgainThenItFinishes() {
    var employer = IdentityFactory.employer();
    var owner = IdentityFactory.owner(employer.getId());
    when(userRepository.findBySubject(SUBJECT)).thenReturn(Optional.of(owner));
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));
    when(identityProvider.findOrCreateOrganization(EMAIL_DOMAIN, employer.getId()))
        .thenReturn(ORGANIZATION_ID);

    var status = service.onboard(COMMAND);

    assertEquals(UserStatus.ACTIVE, status);
    verify(identityProvider, never()).getProfile(anyString());
    verify(employerRepository).save(employer);
    verify(identityProvider).addOrganizationMember(ORGANIZATION_ID, SUBJECT);
    verify(userRepository).save(owner);
  }

  @Test
  @DisplayName(
      "given a member whose founder's onboarding stopped before the link, when onboarded then the"
          + " member's onboarding links the employer but does not add the member")
  void givenMemberWhoseFounderStoppedBeforeLinkWhenOnboardedThenEmployerIsLinkedWithoutMember() {
    var employer = IdentityFactory.employer();
    givenNewAccount(VERIFIED_PROFILE);
    when(employerRepository.findByEmailDomain(EMAIL_DOMAIN)).thenReturn(Optional.of(employer));
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));
    when(identityProvider.findOrCreateOrganization(EMAIL_DOMAIN, employer.getId()))
        .thenReturn(ORGANIZATION_ID);

    var status = service.onboard(COMMAND);

    assertEquals(UserStatus.PENDING_APPROVAL, status);
    verify(employerRepository).save(employer);
    verify(identityProvider, never()).addOrganizationMember(any(), any());
  }

  @Test
  @DisplayName("given an unverified e-mail address, when onboarded then refused and nothing saved")
  void givenUnverifiedEmailAddressWhenOnboardedThenRefusedAndNothingSaved() {
    givenNewAccount(new IdentityProfile(FIRST_NAME, LAST_NAME, new EmailAddress(EMAIL), false));

    assertThrows(OnboardingNotAllowedException.class, () -> service.onboard(COMMAND));

    verify(userRepository, never()).save(any());
    verify(employerRepository, never()).save(any());
  }

  @Test
  @DisplayName("given a public mail domain, when onboarded then refused and nothing saved")
  void givenPublicMailDomainWhenOnboardedThenRefusedAndNothingSaved() {
    givenNewAccount(VERIFIED_PROFILE);
    when(publicEmailDomains.contains(EMAIL_DOMAIN)).thenReturn(true);

    assertThrows(OnboardingNotAllowedException.class, () -> service.onboard(COMMAND));

    verify(userRepository, never()).save(any());
    verify(employerRepository, never()).save(any());
  }

  @Test
  @DisplayName(
      "given the identity provider fails to add the member, when onboarded then the failure"
          + " surfaces and the membership is not recorded")
  void givenIdentityProviderFailsToAddMemberWhenOnboardedThenMembershipIsNotRecorded() {
    var employer = IdentityFactory.linkedEmployer();
    var owner = IdentityFactory.owner(employer.getId());
    when(userRepository.findBySubject(SUBJECT)).thenReturn(Optional.of(owner));
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));
    var failure = new IdentityProviderUnavailableException("add organization member");
    doThrow(failure).when(identityProvider).addOrganizationMember(ORGANIZATION_ID, SUBJECT);

    assertThrows(IdentityProviderUnavailableException.class, () -> service.onboard(COMMAND));

    verify(userRepository, never()).save(any());
  }

  private void givenNewAccount(IdentityProfile profile) {
    when(userRepository.findBySubject(SUBJECT)).thenReturn(Optional.empty());
    when(identityProvider.getProfile(SUBJECT)).thenReturn(profile);
  }

  /** Captures the created employer and serves it from {@code findById}, as the database would. */
  private ArgumentCaptor<Employer> givenEmployerIsReadBackAfterSave() {
    var savedEmployer = ArgumentCaptor.forClass(Employer.class);
    doNothing().when(employerRepository).save(savedEmployer.capture());
    when(employerRepository.findById(any(UUID.class)))
        .thenAnswer(invocation -> Optional.of(savedEmployer.getValue()));
    return savedEmployer;
  }

  private User savedFounder() {
    var savedUser = ArgumentCaptor.forClass(User.class);
    verify(userRepository, atLeastOnce()).save(savedUser.capture());
    return savedUser.getValue();
  }
}
