package eu.taldo.api.adapter.out.ai.mistral;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * The JSON shape the model is forced into for a website profile. {@code describesEmployer} is how
 * the model refuses a page that is not about an organisation without having to write a profile.
 */
record MistralWebsiteProfileResponse(
    @JsonPropertyDescription("False when the text does not describe an organisation.")
        boolean describesEmployer,
    @JsonPropertyDescription("What the organisation does; empty when describesEmployer is false.")
        String summary,
    @JsonPropertyDescription(
            "How the website addresses its readers; empty when describesEmployer is false.")
        String toneOfVoice) {}
