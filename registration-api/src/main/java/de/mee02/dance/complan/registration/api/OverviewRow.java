package de.mee02.dance.complan.registration.api;

import java.util.Map;
import java.util.Optional;

/** One person in the overview of an event; {@code availability} and {@code inLineup} are by competition. */
public record OverviewRow(
        PersonId person,
        String shortName,
        String firstName,
        String lastName,
        boolean answered,
        Map<CompetitionId, Answer> availability,
        Map<CompetitionId, Boolean> inLineup
) {
}
