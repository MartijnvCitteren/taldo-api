package eu.taldo.api.adapter.in.rest.employer.mapper.request;

import eu.taldo.api.application.port.in.employer.command.UpdateEmployerCommand;
import eu.taldo.api.domain.employer.valueobject.EmployerChanges;
import eu.taldo.api.employer.adapter.in.web.contract.EmployerUpdateRequest;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps a change of the employer to an {@link UpdateEmployerCommand}. A part the request leaves out,
 * or sends as {@code null}, stays {@code null} in the changes, so the employer keeps it.
 */
@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface EmployerUpdateRequestMapper {

  @Mapping(target = "changes", source = "request")
  UpdateEmployerCommand toCommand(UUID userId, UUID employerId, EmployerUpdateRequest request);

  EmployerChanges toChanges(EmployerUpdateRequest request);
}
