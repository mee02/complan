package de.mee02.dance.complan.registration.api;

import java.time.LocalDateTime;

/** {@code prefillLineup}: the lineup starts as the members and coaches of the team (the organizers change it afterwards). */
public record NewCompetition(TeamId team, LocalDateTime startsAt, LocalDateTime endsAt, boolean prefillLineup) {
}
