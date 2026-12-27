package de.mee02.dance.complan.registration.api;

import java.time.LocalDateTime;
import java.util.Optional;

/** A competition of an event with what the person said about it and whether the organizers put them in the lineup. */
public record CompetitionInfo(
        CompetitionId id,
        TeamId team,
        String teamLetter,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        boolean inLineup,
        Optional<Versioned<Availability>> availability
) {
}
