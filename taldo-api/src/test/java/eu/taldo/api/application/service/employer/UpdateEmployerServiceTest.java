package eu.taldo.api.application.service.employer;

import static eu.taldo.api.testSupport.IdentityFactory.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import eu.taldo.api.application.port.in.employer.command.UpdateEmployerCommand;
import eu.taldo.api.application.port.out.employer.EmployerRepository;
import eu.taldo.api.application.port.out.employer.WebsiteProfileRepository;
import eu.taldo.api.application.port.out.identity.UserRepository;
import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.WebsiteProfileRequested;
import eu.taldo.api.domain.employer.exception.NotEmployerAdminException;
import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import eu.taldo.api.domain.employer.valueobject.Links;
import eu.taldo.api.domain.identity.User;
import eu.taldo.api.testSupport.IdentityFactory;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class UpdateEmployerServiceTest {
  private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
  private static final String WEBSITE = "https://www.acme.nl";
  private static final EmployerChanges NEW_NAME =
      new EmployerChanges("Acme Logistics B.V.", null, null, null, null);

  @Mock private UserRepository userRepository;
  @Mock private EmployerRepository employerRepository;
  @Mock private WebsiteProfileRepository websiteProfileRepository;
  @Mock private ApplicationEventPublisher eventPublisher;
  @Spy private Clock clock = CLOCK;

  @InjectMocks private UpdateEmployerService service;

  private Employer employer;
  private User owner;

  @BeforeEach
  void setUp() {
    employer = IdentityFactory.employer();
    owner = IdentityFactory.owner(employer.getId());
  }

  @Test
  @DisplayName(
      "given the owner and a new name, when updated then the employer is saved with the owner as"
          + " last modifier and no website profile is touched")
  void givenOwnerAndNewNameWhenUpdatedThenSavedAndNoWebsiteProfileTouched() {
    givenUser(owner);
    givenEmployer();

    var result = service.updateEmployer(command(owner, NEW_NAME));

    verify(employerRepository).save(employer);
    assertEquals(NEW_NAME.name(), result.getName());
    assertEquals(owner.getId(), result.getLastModifiedBy());
    assertEquals(LocalDateTime.now(clock), result.getLastModifiedAt());
    verifyNoInteractions(websiteProfileRepository, eventPublisher);
  }

  @Test
  @DisplayName("given a member, when updated then rejected and nothing is saved")
  void givenMemberWhenUpdatedThenRejectedAndNothingSaved() {
    var member = IdentityFactory.member(employer.getId());
    givenUser(member);
    var command = command(member, NEW_NAME);

    assertThrows(NotEmployerAdminException.class, () -> service.updateEmployer(command));

    verify(employerRepository, never()).save(any());
  }

  @Test
  @DisplayName("given the owner of another employer, when updated then rejected")
  void givenOwnerOfAnotherEmployerWhenUpdatedThenRejected() {
    var otherOwner = IdentityFactory.owner(UUID.randomUUID());
    givenUser(otherOwner);
    var command = new UpdateEmployerCommand(otherOwner.getId(), employer.getId(), NEW_NAME);

    assertThrows(NotEmployerAdminException.class, () -> service.updateEmployer(command));

    verify(employerRepository, never()).save(any());
  }

  @Test
  @DisplayName("given no changes, when updated then nothing is saved")
  void givenNoChangesWhenUpdatedThenNothingSaved() {
    givenUser(owner);
    givenEmployer();

    service.updateEmployer(command(owner, new EmployerChanges(null, null, null, null, null)));

    verify(employerRepository, never()).save(any());
  }

  @Test
  @DisplayName(
      "given a website without a profile, when updated then a pending profile for it is saved and"
          + " announced")
  void givenWebsiteWithoutProfileWhenUpdatedThenPendingProfileSavedAndAnnounced() {
    givenUser(owner);
    givenEmployer();
    when(websiteProfileRepository.findByEmployerId(employer.getId())).thenReturn(Optional.empty());

    service.updateEmployer(command(owner, linksTo(WEBSITE)));

    var savedProfile = ArgumentCaptor.forClass(WebsiteProfile.class);
    verify(websiteProfileRepository).deleteByEmployerId(employer.getId());
    verify(websiteProfileRepository).save(savedProfile.capture());
    assertEquals(WEBSITE, savedProfile.getValue().getWebsite());
    verify(eventPublisher)
        .publishEvent(new WebsiteProfileRequested(savedProfile.getValue().getId()));
  }

  @Test
  @DisplayName(
      "given a ready profile of the same website, when updated then no new profile is requested")
  void givenReadyProfileOfSameWebsiteWhenUpdatedThenNoNewProfile() {
    givenUser(owner);
    givenEmployer();
    var readyProfile = WebsiteProfile.request(employer.getId(), WEBSITE, NOW);
    readyProfile.complete("We deliver.", "Informal.", "model", "version", NOW);
    when(websiteProfileRepository.findByEmployerId(employer.getId()))
        .thenReturn(Optional.of(readyProfile));

    service.updateEmployer(command(owner, linksTo(WEBSITE)));

    verify(websiteProfileRepository, never()).save(any());
    verifyNoInteractions(eventPublisher);
  }

  @Test
  @DisplayName("given links without a website, when updated then the website profile is removed")
  void givenLinksWithoutWebsiteWhenUpdatedThenProfileRemoved() {
    givenUser(owner);
    givenEmployer();

    service.updateEmployer(command(owner, linksTo(null)));

    verify(websiteProfileRepository).deleteByEmployerId(employer.getId());
    verify(websiteProfileRepository, never()).save(any());
    verifyNoInteractions(eventPublisher);
  }

  private void givenUser(User user) {
    when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
  }

  private void givenEmployer() {
    when(employerRepository.findById(employer.getId())).thenReturn(Optional.of(employer));
  }

  private UpdateEmployerCommand command(User user, EmployerChanges changes) {
    return new UpdateEmployerCommand(user.getId(), employer.getId(), changes);
  }

  private static EmployerChanges linksTo(@Nullable String website) {
    return new EmployerChanges(null, null, null, null, new Links(website, null, null, null));
  }
}
