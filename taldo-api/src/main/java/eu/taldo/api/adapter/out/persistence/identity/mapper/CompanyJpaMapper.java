package eu.taldo.api.adapter.out.persistence.identity.mapper;

import eu.taldo.api.adapter.out.persistence.identity.CompanyJpaEntity;
import eu.taldo.api.domain.company.Company;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/** Maps between the {@code Company} aggregate and {@code CompanyJpaEntity}. */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface CompanyJpaMapper {

  CompanyJpaEntity toJpaEntity(Company company);

  Company toDomain(CompanyJpaEntity entity);
}
