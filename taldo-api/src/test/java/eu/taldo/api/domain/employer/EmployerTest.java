package eu.taldo.api.domain.employer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmployerTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 9, 12, 0);
  private static final UUID CREATOR_ID = UUID.randomUUID();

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
}
