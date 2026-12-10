package eu.taldo.api.domain.employer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.taldo.api.domain.employer.valueobject.Address;
import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import eu.taldo.api.domain.employer.valueobject.Links;
import eu.taldo.api.domain.employer.valueobject.Registration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmployerTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 9, 12, 0);
  private static final UUID CREATOR_ID = UUID.randomUUID();
  private static final Address ADDRESS =
      new Address("Ringbaan-West", "240A", "5038 KE", "Tilburg", null, "NL");

  @Test
  @DisplayName(
      "given an e-mail domain and a creator, when created then the employer has that domain, records"
          + " the creator as last modifier and gets an id")
  void givenEmailDomainAndCreatorWhenCreatedThenEmployerRecordsCreatorAsLastModifier() {
    var employer = Employer.create("acme.nl", CREATOR_ID, NOW);

    assertNotNull(employer.getId());
    assertEquals("acme.nl", employer.getEmailDomain());
    assertEquals(CREATOR_ID, employer.getLastModifiedBy());
    assertEquals(NOW, employer.getCreatedAt());
    assertEquals(NOW, employer.getLastModifiedAt());
  }

  @Test
  @DisplayName(
      "given a new employer, when linked to its organization then it records the organization and"
          + " who linked it")
  void givenNewEmployerWhenLinkedToOrganizationThenItRecordsTheOrganizationAndWhoLinkedIt() {
    var employer = Employer.create("acme.nl", CREATOR_ID, NOW);
    var colleagueId = UUID.randomUUID();
    assertFalse(employer.isLinkedToOrganization());

    employer.linkOrganization("organization-id", colleagueId, NOW.plusMinutes(1));

    assertTrue(employer.isLinkedToOrganization());
    assertEquals("organization-id", employer.getOrganizationId());
    assertEquals(colleagueId, employer.getLastModifiedBy());
    assertEquals(NOW.plusMinutes(1), employer.getLastModifiedAt());
  }

  @ParameterizedTest
  @CsvSource({
    "acme.nl, Acme",
    "sales.acme.nl, Acme",
    "acme.co.uk, Acme",
    "acme.com.au, Acme",
    "acme-logistics.nl, Acme-logistics",
    "taldo.eu, Taldo"
  })
  @DisplayName(
      "given an e-mail domain, when created then the name is its registrable label, capitalised")
  void givenEmailDomainWhenCreatedThenNameIsItsRegistrableLabelCapitalised(
      String emailDomain, String expectedName) {
    assertEquals(expectedName, Employer.create(emailDomain, CREATOR_ID, NOW).getName());
  }

  @Test
  @DisplayName("given a builder without last modifier, when built then throws naming the field")
  void givenBuilderWithoutLastModifierWhenBuiltThenThrowsNamingTheField() {
    var builder = Employer.builder().name("Acme").emailDomain("acme.nl").createdAt(NOW);

    var exception = assertThrows(NullPointerException.class, builder::build);

    assertTrue(exception.getMessage().contains("lastModifiedBy"));
  }

  @Test
  @DisplayName("given a builder with an explicit id, when built then the employer has that id")
  void givenBuilderWithExplicitIdWhenBuiltThenTheEmployerHasThatId() {
    var id = UUID.randomUUID();

    var employer =
        Employer.builder()
            .id(id)
            .name("Acme")
            .emailDomain("acme.nl")
            .lastModifiedBy(CREATOR_ID)
            .createdAt(NOW)
            .build();

    assertEquals(id, employer.getId());
  }

  @Test
  @DisplayName("given two employers, when compared then equality follows the id")
  void givenTwoEmployersWhenComparedThenEqualityFollowsTheId() {
    var id = UUID.randomUUID();
    var employer =
        Employer.builder()
            .id(id)
            .name("Acme")
            .emailDomain("acme.nl")
            .lastModifiedBy(CREATOR_ID)
            .createdAt(NOW);

    assertEquals(employer.build(), employer.build());
    assertEquals(employer.build().hashCode(), employer.build().hashCode());
    assertNotEquals(
        Employer.create("acme.nl", CREATOR_ID, NOW), Employer.create("acme.nl", CREATOR_ID, NOW));
  }

  @Test
  @DisplayName(
      "given an employer with a description and address, when only the name is changed then the"
          + " description and address stay and the changer is recorded")
  void givenEmployerWithDescriptionAndAddressWhenOnlyNameChangedThenRestStays() {
    var employer = Employer.create("acme.nl", CREATOR_ID, NOW);
    employer.change(new EmployerChanges(null, "We deliver.", ADDRESS, null, null), CREATOR_ID, NOW);
    var adminId = UUID.randomUUID();

    employer.change(
        new EmployerChanges("Acme Logistics B.V.", null, null, null, null),
        adminId,
        NOW.plusHours(1));

    assertEquals("Acme Logistics B.V.", employer.getName());
    assertEquals("We deliver.", employer.getDescription());
    assertEquals(ADDRESS, employer.getAddress());
    assertEquals("acme.nl", employer.getEmailDomain());
    assertEquals(adminId, employer.getLastModifiedBy());
    assertEquals(NOW.plusHours(1), employer.getLastModifiedAt());
  }

  @Test
  @DisplayName(
      "given an employer with links, when new links are sent then they replace the old ones as a"
          + " whole")
  void givenEmployerWithLinksWhenNewLinksSentThenReplacedAsWhole() {
    var employer = Employer.create("acme.nl", CREATOR_ID, NOW);
    var links =
        new Links("https://www.acme.nl", "https://www.linkedin.com/company/acme", null, null);
    employer.change(new EmployerChanges(null, null, null, null, links), CREATOR_ID, NOW);
    var newLinks = new Links(null, "https://www.linkedin.com/company/acme", null, null);

    employer.change(new EmployerChanges(null, null, null, null, newLinks), CREATOR_ID, NOW);

    assertEquals(newLinks, employer.getLinks());
    assertNull(employer.getWebsite());
  }

  @Test
  @DisplayName(
      "given an employer with registration numbers and links, when empty sections are sent then"
          + " it has none")
  void givenRegistrationAndLinksWhenEmptySectionsSentThenNone() {
    var employer = Employer.create("acme.nl", CREATOR_ID, NOW);
    employer.change(
        new EmployerChanges(
            null,
            null,
            null,
            new Registration("12345678", null),
            new Links("https://www.acme.nl", null, null, null)),
        CREATOR_ID,
        NOW);

    employer.change(
        new EmployerChanges(
            null, null, null, new Registration(null, null), new Links(null, null, null, null)),
        CREATOR_ID,
        NOW);

    assertNull(employer.getRegistration());
    assertNull(employer.getLinks());
  }

  @Test
  @DisplayName("given an employer without links, when asked for its website then null")
  void givenEmployerWithoutLinksWhenAskedForWebsiteThenNull() {
    assertNull(Employer.create("acme.nl", CREATOR_ID, NOW).getWebsite());
  }

  @Test
  @DisplayName("given changes without any part, when checked then they are empty")
  void givenChangesWithoutAnyPartWhenCheckedThenEmpty() {
    assertTrue(new EmployerChanges(null, null, null, null, null).isEmpty());
    assertFalse(new EmployerChanges(null, "We deliver.", null, null, null).isEmpty());
  }
}
