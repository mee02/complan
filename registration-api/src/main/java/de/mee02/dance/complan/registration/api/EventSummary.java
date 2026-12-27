package de.mee02.dance.complan.registration.api;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

/** {@code open}: answers may be changed now (not locked and before the deadline). */
public record EventSummary(
        EventId id,
        String name,
        String venue,
        LocalDateTime startsAt,
        Optional<Instant> deadline,
        boolean locked,
        boolean open,
        boolean answered
) {
}
