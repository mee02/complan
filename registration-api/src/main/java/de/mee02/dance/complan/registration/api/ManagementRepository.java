package de.mee02.dance.complan.registration.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Organizing an event and managing roles; every method checks a {@link Permission} of the actor. */
public interface ManagementRepository {
    /** Needs {@link Permission#RESPONSES_READ}: who answered, who is missing, who is in the lineup. */
    Overview overview(PersonId actor, EventId event);

    /** Needs {@link Permission#LINEUP_EDIT} for the team of the competition. Works while the plan is locked, too. */
    void setLineup(PersonId actor, CompetitionId competition, Set<PersonId> people);

    /** Needs {@link Permission#EVENT_LOCK}. */
    void setPlanLocked(PersonId actor, EventId event, boolean locked);

    /** Needs {@link Permission#EVENT_LOCK}; empty removes the deadline. */
    void setDeadline(PersonId actor, EventId event, Optional<Instant> deadline);

    List<Role> roles();

    /** Needs {@link Permission#ROLES_MANAGE}. With a team, the role only applies to that team's members and coaches. */
    void assignRole(PersonId actor, PersonId person, RoleId role, Optional<TeamId> team);

    /** Needs {@link Permission#ROLES_MANAGE}. */
    void revokeRole(PersonId actor, PersonId person, RoleId role, Optional<TeamId> team);
}
