package de.mee02.dance.complan.registration.api;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Creating and changing people, teams, events and competitions. Needs {@link Permission#PEOPLE_MANAGE} or
 * {@link Permission#EVENTS_MANAGE} for everybody (not for one team). New rows start at version 0.
 */
public interface AdministrationRepository {
    List<TeamInfo> teams();

    /** Needs PEOPLE_MANAGE. The letter must be new. */
    TeamId createTeam(PersonId actor, char letter, League league);

    /**
     * Needs PEOPLE_MANAGE. The short name is what the planner knows the person by and must be new. The person then
     * enters the rest themselves ({@link ProfileRepository#updateProfile}).
     */
    PersonId createPerson(PersonId actor, NewPerson person);

    /**
     * Needs PEOPLE_MANAGE. Adds the person to the team as dancer or coach, or removes them from that role; both are
     * fine when it is already so. Competitions that exist keep their lineup.
     */
    void setTeamMembership(PersonId actor, PersonId person, TeamId team, TeamRole role, boolean member);

    /** Needs EVENTS_MANAGE. The name must be new. */
    EventId createEvent(PersonId actor, EventDetails event);

    Versioned<EventData> event(EventId event);

    /** Needs EVENTS_MANAGE. */
    Versioned<EventData> updateEvent(PersonId actor, EventId event, EventDetails details, int expectedVersion);

    /** Needs EVENTS_MANAGE. Only an event without answers can be deleted; its competitions and lineups go with it. */
    void deleteEvent(PersonId actor, EventId event, int expectedVersion);

    /** By start time. */
    List<Versioned<CompetitionData>> competitions(EventId event);

    /** Needs EVENTS_MANAGE. */
    CompetitionId addCompetition(PersonId actor, EventId event, NewCompetition competition);

    /** Needs EVENTS_MANAGE. The team of a competition cannot change: delete it and add another. */
    Versioned<CompetitionData> updateCompetitionTimes(PersonId actor, CompetitionId competition,
                                                      LocalDateTime startsAt, LocalDateTime endsAt, int expectedVersion);

    /** Needs EVENTS_MANAGE. Only a competition nobody has answered for can be deleted; its lineup goes with it. */
    void deleteCompetition(PersonId actor, CompetitionId competition, int expectedVersion);
}
