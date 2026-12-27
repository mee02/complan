package de.mee02.dance.complan.registration.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * What a person enters for events. Anybody may answer for any competition of an open event; changes are rejected with
 * an {@link EventClosedException} once the plan is locked or the deadline has passed.
 */
public interface RegistrationRepository {
    /** All events that have not ended yet, with the person's state. */
    List<EventSummary> events(PersonId person);

    EventForm form(PersonId actor, EventId event);

    /** Creates the answer ({@code expectedVersion} null) or changes it. */
    Versioned<EventAnswer> saveEventAnswer(PersonId actor, EventId event, EventAnswer answer, Integer expectedVersion);

    /** Creates the answer ({@code expectedVersion} null) or changes it. */
    Versioned<Availability> saveAvailability(PersonId actor, CompetitionId competition, Availability availability,
                                             Integer expectedVersion);
}
