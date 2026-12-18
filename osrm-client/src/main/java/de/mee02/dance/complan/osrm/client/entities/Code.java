package de.mee02.dance.complan.osrm.client.entities;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum Code {
    @JsonProperty("Ok")
    OK,
    @JsonProperty("InvalidUrl")
    INVALID_URL,
    @JsonProperty("InvalidService")
    INVALID_SERVICE,
    @JsonProperty("InvalidVersion")
    INVALID_VERSION,
    @JsonProperty("InvalidOptions")
    INVALID_OPTIONS,
    @JsonProperty("InvalidQuery")
    INVALID_QUERY,
    @JsonProperty("InvalidValue")
    INVALID_VALUE,
    @JsonProperty("NoSegment")
    NO_SEGMENT,
    @JsonProperty("TooBig")
    TOO_BIG,
    @JsonProperty("DisabledDataset")
    DISABLED_DATASET,
    @JsonProperty("NoRoute")
    NO_ROUTE
}
