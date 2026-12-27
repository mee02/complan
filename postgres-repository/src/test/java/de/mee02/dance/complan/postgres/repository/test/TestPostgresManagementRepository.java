package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.postgres.repository.PostgresManagementRepository;
import de.mee02.dance.complan.postgres.repository.PostgresPlanningRepository;
import de.mee02.dance.complan.postgres.repository.PostgresProfileRepository;
import de.mee02.dance.complan.postgres.repository.PostgresRegistrationRepository;
import de.mee02.dance.complan.registration.api.Answer;
import de.mee02.dance.complan.registration.api.Availability;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.Overview;
import de.mee02.dance.complan.registration.api.OverviewRow;
import de.mee02.dance.complan.registration.api.Permission;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Role;
import de.mee02.dance.complan.registration.api.RoleId;
import de.mee02.dance.complan.registration.api.TeamId;
import de.mee02.dance.complan.registration.api.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Roles of seed.sql: P3 coach of A (scoped), ORG organizer, ADM admin, OB (7) organizer of team B only. */
public class TestPostgresManagementRepository {
    private static final PersonId P01 = new PersonId(1), P02 = new PersonId(2), P3 = new PersonId(3), ORG = new PersonId(4),
            ADM = new PersonId(5), P06 = new PersonId(6), OB = new PersonId(7);
    private static final EventId EVENT = new EventId(1);
    private static final CompetitionId C1 = new CompetitionId(1), C3 = new CompetitionId(3);

    private DataSource db;
    private PostgresManagementRepository management;

    @BeforeEach
    void database() throws Exception {
        db = TestDatabase.seeded();
        management = new PostgresManagementRepository(db);
    }

    private static OverviewRow row(Overview overview, String shortName) {
        return overview.rows().stream().filter(r -> r.shortName().equals(shortName)).findFirst().orElseThrow();
    }

    @Test
    void theOverviewShowsWhoAnsweredAndWhoIsMissing() {
        var registration = new PostgresRegistrationRepository(db);
        registration.saveEventAnswer(P01, EVENT, new de.mee02.dance.complan.registration.api.EventAnswer(false, false, false, true, true,
                Optional.empty(), Optional.empty(), Optional.empty()), null);
        registration.saveAvailability(P02, C1, new Availability(Answer.MAYBE, Optional.empty()), null);

        Overview overview = management.overview(ORG, EVENT);
        assertEquals(List.of("P01", "P02", "P06", "P3"), overview.rows().stream().map(OverviewRow::shortName).toList());
        assertTrue(row(overview, "P01").answered());
        assertFalse(row(overview, "P02").answered());
        assertEquals(Answer.MAYBE, row(overview, "P02").availability().get(C1));
        assertTrue(row(overview, "P02").inLineup().get(C1));
        assertFalse(row(overview, "P06").inLineup().get(C1));
        assertTrue(row(overview, "P06").inLineup().get(C3));
    }

    @Test
    void aTeamScopedOrganizerSeesOnlyTheirTeam() {
        Overview overview = management.overview(OB, EVENT);
        assertEquals(List.of("P06"), overview.rows().stream().map(OverviewRow::shortName).toList());
        assertEquals(Set.of(C3), row(overview, "P06").inLineup().keySet());
    }

    @Test
    void withoutThePermissionThereIsNoOverview() {
        assertThrows(ForbiddenException.class, () -> management.overview(P01, EVENT));
        assertThrows(ForbiddenException.class, () -> management.overview(P3, EVENT));         // coach: no RESPONSES_READ
        assertThrows(NotFoundException.class, () -> management.overview(ORG, new EventId(99)));
    }

    @Test
    void theLineupIsChangedByThoseWhoMayEditItForThatTeam() {
        management.setLineup(ORG, C1, Set.of(P01, P06));
        Overview overview = management.overview(ORG, EVENT);
        assertTrue(row(overview, "P01").inLineup().get(C1));
        assertFalse(row(overview, "P02").inLineup().get(C1));
        assertTrue(row(overview, "P06").inLineup().get(C1));
        assertEquals("4", scalar("SELECT nominated_by FROM competition_person WHERE competition = 1 AND person = 6"));

        assertThrows(ForbiddenException.class, () -> management.setLineup(OB, C1, Set.of(P01)));   // team A, OB is organizer of B
        management.setLineup(OB, C3, Set.of());
        assertFalse(row(management.overview(ORG, EVENT), "P06").inLineup().get(C3));
        assertThrows(ForbiddenException.class, () -> management.setLineup(P01, C1, Set.of(P01)));
        assertThrows(ValidationException.class, () -> management.setLineup(ORG, C1, Set.of(new PersonId(99))));
        assertEquals("0", scalar("SELECT count(*) FROM competition_person WHERE competition = 1 AND person = 3"));   // removed
    }

    @Test
    void aRejectedLineupChangesNothing() {
        assertThrows(ValidationException.class, () -> management.setLineup(ORG, C1, Set.of(P01, new PersonId(99))));
        assertEquals("3", scalar("SELECT count(*) FROM competition_person WHERE competition = 1"));
    }

    private String scalar(String sql) {
        try (var c = db.getConnection(); var st = c.createStatement(); var rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void onlyThoseWithEventLockLockAndSetDeadlines() {
        assertThrows(ForbiddenException.class, () -> management.setPlanLocked(P01, EVENT, true));
        assertThrows(ForbiddenException.class, () -> management.setPlanLocked(OB, EVENT, true));       // scoped: not for events
        assertThrows(ForbiddenException.class, () -> management.setDeadline(P3, EVENT, Optional.empty()));
        management.setPlanLocked(ORG, EVENT, true);
        assertEquals("t", scalar("SELECT plan_locked FROM event WHERE id = 1"));
        assertThrows(NotFoundException.class, () -> management.setPlanLocked(ORG, new EventId(99), true));
    }

    @Test
    void rolesAreAssignedAndRevokedByThoseWhoManageRoles() {
        List<Role> roles = management.roles();
        assertEquals(List.of("coach", "organizer", "admin"), roles.stream().map(Role::name).toList());
        Role coach = roles.get(0);
        assertTrue(coach.permissions().contains(Permission.PROFILE_READ_DIET));
        assertFalse(coach.permissions().contains(Permission.ROLES_MANAGE));

        var profiles = new PostgresProfileRepository(db);
        assertThrows(ForbiddenException.class, () -> profiles.profile(P02, P01));
        management.assignRole(ADM, P02, coach.id(), Optional.of(new TeamId(1)));
        management.assignRole(ADM, P02, coach.id(), Optional.of(new TeamId(1)));                       // again: nothing happens
        assertTrue(profiles.profile(P02, P01).value().diets().visible());
        assertThrows(ForbiddenException.class, () -> profiles.profile(P02, P06));                       // other team

        management.revokeRole(ADM, P02, coach.id(), Optional.of(new TeamId(1)));
        assertThrows(ForbiddenException.class, () -> profiles.profile(P02, P01));

        management.assignRole(ADM, P02, coach.id(), Optional.empty());                                  // for everybody
        assertTrue(profiles.profile(P02, P06).value().diets().visible());
        management.revokeRole(ADM, P02, coach.id(), Optional.empty());
        assertThrows(ForbiddenException.class, () -> profiles.profile(P02, P06));
    }

    @Test
    void roleManagementIsNotForOrganizersAndNeedsKnownIds() {
        assertThrows(ForbiddenException.class, () -> management.assignRole(ORG, P02, new RoleId(3), Optional.empty()));
        assertThrows(ForbiddenException.class, () -> management.revokeRole(P01, ADM, new RoleId(3), Optional.empty()));
        assertThrows(NotFoundException.class, () -> management.assignRole(ADM, P02, new RoleId(99), Optional.empty()));
        assertThrows(NotFoundException.class, () -> management.assignRole(ADM, new PersonId(99), new RoleId(1), Optional.empty()));
    }

    @Test
    void thePlannerReadsTheLineupMadeThroughTheApi() {
        management.setLineup(ORG, C1, Set.of(P01));
        var event = new PostgresPlanningRepository(db).loadEvent("Test Event");
        var competition = event.competitions().stream().filter(c -> c.startTime().getHour() == 8).findFirst().orElseThrow();
        assertEquals(Set.of("P01"), competition.people().stream().map(p -> p.name()).collect(java.util.stream.Collectors.toSet()));
    }
}
