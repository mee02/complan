package de.mee02.dance.complan.registration.api;

import java.time.LocalDateTime;

public record CompetitionData(CompetitionId id, EventId event, TeamId team, LocalDateTime startsAt, LocalDateTime endsAt) {
}
