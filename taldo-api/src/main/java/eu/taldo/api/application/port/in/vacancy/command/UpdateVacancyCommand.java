package eu.taldo.api.application.port.in.vacancy.command;

import eu.taldo.api.domain.vacancy.valueobject.ContactPerson;
import eu.taldo.api.domain.vacancy.valueobject.HoursPerWeek;
import eu.taldo.api.domain.vacancy.valueobject.Language;
import eu.taldo.api.domain.vacancy.valueobject.Location;
import eu.taldo.api.domain.vacancy.valueobject.Offer;
import eu.taldo.api.domain.vacancy.valueobject.VacancyCategory;
import eu.taldo.api.domain.vacancy.valueobject.VacancyDescription;
import eu.taldo.api.domain.vacancy.valueobject.WorkplaceType;
import java.util.UUID;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * The parts of an existing vacancy to change. A part that is {@code null} stays as it is; a part
 * that is given replaces the current one as a whole.
 */
@Builder
public record UpdateVacancyCommand(
    UUID employerId,
    UUID vacancyId,
    @Nullable String jobTitle,
    @Nullable Language language,
    @Nullable VacancyCategory category,
    @Nullable Location location,
    @Nullable WorkplaceType workplaceType,
    @Nullable HoursPerWeek hoursPerWeek,
    @Nullable VacancyDescription description,
    @Nullable ContactPerson contactPerson,
    @Nullable Offer offer) {

  /** Redacted to the ids: the contact person is personal data and the description is long. */
  @Override
  public String toString() {
    return "UpdateVacancyCommand[employerId=" + employerId + ", vacancyId=" + vacancyId + "]";
  }
}
