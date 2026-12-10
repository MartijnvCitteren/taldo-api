package eu.taldo.api.application.port.in.vacancy.command;

import java.util.UUID;
import lombok.Builder;

@Builder
public record SetManualVacancyDescriptionCommand(
    UUID employerId,
    UUID vacancyId,
    String summary,
    String jobDescription,
    String tasks,
    String whatWeOffer,
    String aboutUs) {}
