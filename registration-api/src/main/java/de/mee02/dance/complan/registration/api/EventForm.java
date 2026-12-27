package de.mee02.dance.complan.registration.api;

import java.util.List;
import java.util.Optional;

public record EventForm(
        EventSummary event,
        List<CompetitionInfo> competitions,
        Optional<Versioned<EventAnswer>> answer
) {
}
