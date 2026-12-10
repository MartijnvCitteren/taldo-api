package eu.taldo.api.domain.employer;

import java.util.UUID;

/**
 * Domain event: a website profile was saved as {@code PENDING} and waits for the website to be read
 * and summarised. Carries only the id; whoever handles it loads the profile itself.
 */
public record WebsiteProfileRequested(UUID profileId) {}
