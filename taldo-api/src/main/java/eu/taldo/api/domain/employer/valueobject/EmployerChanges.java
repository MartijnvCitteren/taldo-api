package eu.taldo.api.domain.employer.valueobject;

/**
 * What a user changes on an employer. A {@code null} part stays as it is; a part that is given
 * replaces the current one as a whole, so a field left out inside it is cleared.
 */
public record EmployerChanges(
    String name, String description, Address address, Registration registration, Links links) {

  /** Whether nothing is changed at all. */
  public boolean isEmpty() {
    return name == null
        && description == null
        && address == null
        && registration == null
        && links == null;
  }
}
