package eu.taldo.api.adapter.in.rest.vacancy.mapper.request;

import eu.taldo.api.application.port.in.vacancy.command.SetManualVacancyDescriptionCommand;
import eu.taldo.api.vacancy.adapter.in.web.contract.VacancyDescriptionRequest;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    unmappedSourcePolicy = ReportingPolicy.IGNORE,
    unmappedTargetPolicy = ReportingPolicy.WARN)
public interface VacancyDescriptionRequestMapper {

  @Mapping(target = "employerId", source = "employerId")
  @Mapping(target = "vacancyId", source = "id")
  SetManualVacancyDescriptionCommand toCommand(
      UUID employerId, UUID id, VacancyDescriptionRequest request);
}
