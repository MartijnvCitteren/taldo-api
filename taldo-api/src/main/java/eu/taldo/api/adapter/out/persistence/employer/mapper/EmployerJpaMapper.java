package eu.taldo.api.adapter.out.persistence.employer.mapper;

import eu.taldo.api.adapter.out.persistence.employer.EmployerJpaEntity;
import eu.taldo.api.domain.employer.Employer;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/** Maps between the {@code Employer} aggregate and {@code EmployerJpaEntity}. */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface EmployerJpaMapper {

  EmployerJpaEntity toJpaEntity(Employer employer);

  Employer toDomain(EmployerJpaEntity entity);
}
