package eu.taldo.api.domain.vacancy.valueobject;

/**
 * A status change a user asks for. Each transition names the statuses it may start from, so the
 * vacancy can refuse one that skips a step, such as filling a vacancy that was never published.
 */
public enum VacancyTransition {
  PUBLISH(VacancyStatus.PUBLISHED),
  FILL(VacancyStatus.FILLED),
  CLOSE(VacancyStatus.CLOSED);

  private final VacancyStatus target;

  VacancyTransition(VacancyStatus target) {
    this.target = target;
  }

  public VacancyStatus getTarget() {
    return target;
  }

  public boolean isAllowedFrom(VacancyStatus status) {
    return switch (this) {
      case PUBLISH -> status == VacancyStatus.DRAFT;
      case FILL -> status == VacancyStatus.PUBLISHED;
      case CLOSE -> status == VacancyStatus.DRAFT || status == VacancyStatus.PUBLISHED;
    };
  }
}
