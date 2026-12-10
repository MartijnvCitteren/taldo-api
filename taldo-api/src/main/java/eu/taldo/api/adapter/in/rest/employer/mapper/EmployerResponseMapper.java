package eu.taldo.api.adapter.in.rest.employer.mapper;

import eu.taldo.api.domain.employer.Employer;
import eu.taldo.api.domain.employer.WebsiteProfile;
import eu.taldo.api.domain.employer.valueobject.WebsiteProfileStatus;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps an {@code Employer} and its website profile to the contract. A part that is not filled in is
 * {@code null}, as the contract promises. The profile's model, prompt version and failure reason
 * are internal and left out.
 */
@Mapper(
    componentModel = "spring",
    imports = WebsiteProfileStatus.class,
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface EmployerResponseMapper {

  /**
   * Maps the employer with its website profile.
   *
   * @param websiteProfile {@code null} when the employer has no website
   */
  @Mapping(target = "websiteProfile", source = "websiteProfile")
  EmployerResponse toResponse(Employer employer, WebsiteProfile websiteProfile);

  /** {@code generatedAt} is when the profile became ready, so a failed one has none. */
  @Mapping(
      target = "generatedAt",
      source = "completedAt",
      conditionExpression = "java(profile.getStatus() == WebsiteProfileStatus.READY)")
  eu.taldo.api.employer.adapter.in.web.contract.WebsiteProfile toWebsiteProfile(
      WebsiteProfile profile);

  /** Reads stored timestamps as UTC, like {@code VacancyResponseMapper}. */
  default OffsetDateTime map(LocalDateTime localDateTime) {
    return localDateTime == null ? null : localDateTime.atOffset(ZoneOffset.UTC);
  }
}
