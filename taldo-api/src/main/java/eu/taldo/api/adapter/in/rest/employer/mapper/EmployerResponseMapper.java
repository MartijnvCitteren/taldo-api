package eu.taldo.api.adapter.in.rest.employer.mapper;

import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps an {@code Employer} to the contract. The employer has no description, address, registration
 * numbers or links yet: nothing can fill them in before {@code PATCH /employer} exists, so they are
 * {@code null}, as the contract promises for fields not filled in yet.
 */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface EmployerResponseMapper {

  @Mapping(target = "description", ignore = true)
  @Mapping(target = "address", ignore = true)
  @Mapping(target = "registration", ignore = true)
  @Mapping(target = "links", ignore = true)
  EmployerResponse toResponse(Employer employer);

  /** Reads stored timestamps as UTC, like {@code VacancyResponseMapper}. */
  default OffsetDateTime map(LocalDateTime localDateTime) {
    return localDateTime == null ? null : localDateTime.atOffset(ZoneOffset.UTC);
  }
}
