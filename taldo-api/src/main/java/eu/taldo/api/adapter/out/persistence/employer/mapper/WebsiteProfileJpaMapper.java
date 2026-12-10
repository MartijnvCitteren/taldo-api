package eu.taldo.api.adapter.out.persistence.employer.mapper;

import eu.taldo.api.adapter.out.persistence.employer.WebsiteProfileJpaEntity;
import eu.taldo.api.domain.employer.WebsiteProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps between the {@code WebsiteProfile} aggregate and {@code WebsiteProfileJpaEntity}. The
 * employer reference is set by the repository adapter.
 */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface WebsiteProfileJpaMapper {

  @Mapping(target = "employer", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "lastModifiedAt", ignore = true)
  @Mapping(target = "lastModifiedBy", ignore = true)
  WebsiteProfileJpaEntity toJpaEntity(WebsiteProfile profile);

  @Mapping(target = "employerId", source = "employer.id")
  WebsiteProfile toDomain(WebsiteProfileJpaEntity entity);
}
