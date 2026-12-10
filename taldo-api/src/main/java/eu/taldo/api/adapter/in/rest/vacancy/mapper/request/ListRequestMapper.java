package eu.taldo.api.adapter.in.rest.vacancy.mapper.request;

import eu.taldo.api.adapter.in.rest.vacancy.exception.InvalidVacancyListRequestException;
import eu.taldo.api.adapter.in.rest.vacancy.mapper.OffsetCursor;
import eu.taldo.api.application.port.in.identity.ActingUser;
import eu.taldo.api.application.port.in.vacancy.command.ListVacanciesCommand;
import eu.taldo.api.application.port.in.vacancy.query.SortByEnum;
import eu.taldo.api.application.port.in.vacancy.query.SortDirectionEnum;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyCategory;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyStatus;
import java.time.LocalDate;
import java.util.List;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.ValueMapping;

/**
 * Maps the query parameters of {@code GET /vacancy} to a {@link ListVacanciesCommand}. A filter the
 * request leaves out stays {@code null} in the command; the cursor becomes the offset to start at.
 */
@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    uses = {VacancyCategoryMapper.class, OffsetCursor.class},
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN,
    unexpectedValueMappingException = InvalidVacancyListRequestException.class)
public interface ListRequestMapper {

  @Mapping(target = "employerId", source = "actingUser.employerId")
  @Mapping(target = "userId", source = "actingUser.userId")
  @Mapping(target = "offset", source = "cursor", qualifiedByName = "toOffset")
  ListVacanciesCommand toCommand(
      ActingUser actingUser,
      String jobTitle,
      List<VacancyStatus> status,
      List<VacancyCategory> category,
      LocalDate createdFrom,
      LocalDate createdTo,
      Integer openDaysMin,
      Integer openDaysMax,
      String contactPersonName,
      String sortBy,
      String sortDir,
      String cursor,
      int limit);

  /**
   * No vacancy is archived yet (soft delete is not built), so {@code ARCHIVED} is left out: on its
   * own it leaves an empty list, which matches nothing.
   */
  default List<eu.taldo.api.domain.vacancy.valueobject.VacancyStatus> toDomainStatuses(
      List<VacancyStatus> status) {
    if (status == null) {
      return null;
    }
    return status.stream()
        .filter(requested -> requested != VacancyStatus.ARCHIVED)
        .map(this::toDomainStatus)
        .toList();
  }

  @ValueMapping(source = "ARCHIVED", target = MappingConstants.THROW_EXCEPTION)
  eu.taldo.api.domain.vacancy.valueobject.VacancyStatus toDomainStatus(VacancyStatus status);

  /**
   * The contract's sort values; anything else throws {@link InvalidVacancyListRequestException}.
   */
  @ValueMapping(source = "createdAt", target = "CREATION_DATE")
  @ValueMapping(source = "jobTitle", target = "JOB_TITLE")
  @ValueMapping(source = "openDays", target = "DAYS_OPEN")
  @ValueMapping(source = MappingConstants.ANY_UNMAPPED, target = MappingConstants.THROW_EXCEPTION)
  SortByEnum toSortBy(String sortBy);

  @ValueMapping(source = "ASC", target = "ASCENDING")
  @ValueMapping(source = "DESC", target = "DESCENDING")
  @ValueMapping(source = MappingConstants.ANY_UNMAPPED, target = MappingConstants.THROW_EXCEPTION)
  SortDirectionEnum toSortDirection(String sortDir);
}
