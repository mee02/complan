package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.postgres.repository.PostgresAdministrationRepository;
import de.mee02.dance.complan.postgres.repository.PostgresManagementRepository;
import de.mee02.dance.complan.postgres.repository.PostgresPlanningRepository;
import de.mee02.dance.complan.postgres.repository.PostgresProfileRepository;
import de.mee02.dance.complan.postgres.repository.PostgresRegistrationRepository;
import de.mee02.dance.complan.registration.api.Answer;
import de.mee02.dance.complan.registration.api.Availability;
import de.mee02.dance.complan.registration.api.CompetitionData;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.ConflictException;
import de.mee02.dance.complan.registration.api.EventData;
import de.mee02.dance.complan.registration.api.EventDetails;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.League;
import de.mee02.dance.complan.registration.api.NewCompetition;
import de.mee02.dance.complan.registration.api.NewPerson;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.TeamId;
import de.mee02.dance.complan.registration.api.TeamInfo;
import de.mee02.dance.complan.registration.api.TeamRole;
import de.mee02.dance.complan.registration.api.ValidationException;
import de.mee02.dance.complan.registration.api.Versioned;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** seed.sql: ORG (4) is an organizer and ADM (5) an admin, both may manage people and events; P01 (1) has no role. */
public class TestPostgresAdministrationRepository {
    private static final PersonId P01 = new PersonId(1), ORG = new PersonId(4), ADM = new PersonId(5), OB = new PersonId(7);
    private static final Place HALL = new Place("Sporthalle Teststadt, Hauptstrasse 1", new BigDecimal("48.1234567"), new BigDecimal("9.7654321"));
    private static final LocalDateTime START = LocalDateTime.of(2099, 5, 1, 9, 0), END = LocalDateTime.of(2099, 5, 1, 17, 0);

    private DataSource db;
    private PostgresAdministrationRepository admin;

    @BeforeEach
    void database() throws Exception {
        db = TestDatabase.seeded();
        admin = new PostgresAdministrationRepository(db);
    }

    private String scalar(String sql) throws Exception {
        try (var c = db.getConnection(); var st = c.createStatement(); var rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    @Test
    void teamsAreListedAndCreated() {
        assertEquals(List.of('A', 'B'), admin.teams().stream().map(TeamInfo::letter).toList());
        TeamId c = admin.createTeam(ORG, 'C', League.BL2);
        TeamInfo created = admin.teams().stream().filter(t -> t.id().equals(c)).findFirst().orElseThrow();
        assertEquals(League.BL2, created.league());           // "2BL" in the database
        assertEquals("letter", assertThrows(ValidationException.class, () -> admin.createTeam(ORG, 'C', League.OL)).field());
        assertThrows(ValidationException.class, () -> admin.createTeam(ORG, '1', League.OL));
        assertThrows(ForbiddenException.class, () -> admin.createTeam(P01, 'D', League.OL));
    }

    @Test
    void aPersonIsCreatedAndThenEntersTheRestThemselves() {
        PersonId id = admin.createPerson(ORG, new NewPerson("N1", "Neu", "Person", LocalDate.of(2003, 3, 3)));
        var profiles = new PostgresProfileRepository(db);
        var profile = profiles.profile(id, id);
        assertEquals("N1", profile.value().shortName());
        assertEquals(LocalDate.of(2003, 3, 3), profile.value().birthDate().get());
        assertEquals("H", profile.value().license().get().comfortClass());          // the defaults of a person
        assertEquals(null, profile.value().license().get().since());
        assertEquals(0, profile.version());
        assertEquals(List.of(), profiles.cars(id, id));
    }

    @Test
    void aNewPersonCanBeLoadedByThePlannerOnceTheyAreInALineup() throws Exception {
        PersonId id = admin.createPerson(ORG, new NewPerson("N1", "Neu", "Person", LocalDate.of(2003, 3, 3)));
        new PostgresManagementRepository(db).setLineup(ORG, new CompetitionId(1), Set.of(id));
        Event event = new PostgresPlanningRepository(db).loadEvent("Test Event");
        var people = event.competitions().stream().filter(c -> c.startTime().getHour() == 8).findFirst().orElseThrow().people();
        assertEquals(Set.of("N1"), people.stream().map(p -> p.name()).collect(Collectors.toSet()));
    }

    @Test
    void personDataIsValidatedAndTheShortNameIsUnique() {
        LocalDate born = LocalDate.of(2003, 3, 3);
        assertEquals("shortName", assertThrows(ValidationException.class, () -> admin.createPerson(ORG, new NewPerson("P01", "A", "B", born))).field());
        assertEquals("shortName", assertThrows(ValidationException.class, () -> admin.createPerson(ORG, new NewPerson("TOOLONG", "A", "B", born))).field());
        assertEquals("shortName", assertThrows(ValidationException.class, () -> admin.createPerson(ORG, new NewPerson("a b", "A", "B", born))).field());
        assertEquals("lastName", assertThrows(ValidationException.class, () -> admin.createPerson(ORG, new NewPerson("OK", "A", " ", born))).field());
        assertEquals("birthDate", assertThrows(ValidationException.class, () -> admin.createPerson(ORG, new NewPerson("OK", "A", "B", LocalDate.of(2999, 1, 1)))).field());
        assertThrows(ForbiddenException.class, () -> admin.createPerson(P01, new NewPerson("OK", "A", "B", born)));
        assertThrows(ForbiddenException.class, () -> admin.createPerson(OB, new NewPerson("OK", "A", "B", born)));
    }

    @Test
    void teamMembershipIsSetAndRemovedPerRole() throws Exception {
        PersonId id = admin.createPerson(ORG, new NewPerson("N1", "Neu", "Person", LocalDate.of(2003, 3, 3)));
        admin.setTeamMembership(ORG, id, new TeamId(2), TeamRole.DANCER, true);
        admin.setTeamMembership(ORG, id, new TeamId(2), TeamRole.DANCER, true);                 // again: no second row
        admin.setTeamMembership(ORG, id, new TeamId(2), TeamRole.COACH, true);
        assertEquals("1", scalar("SELECT count(*) FROM member WHERE person = " + id.value()));
        assertEquals("1", scalar("SELECT count(*) FROM coach WHERE person = " + id.value()));
        admin.setTeamMembership(ORG, id, new TeamId(2), TeamRole.DANCER, false);
        admin.setTeamMembership(ORG, id, new TeamId(2), TeamRole.DANCER, false);               // again: nothing
        assertEquals("0", scalar("SELECT count(*) FROM member WHERE person = " + id.value()));
        assertEquals("1", scalar("SELECT count(*) FROM coach WHERE person = " + id.value()));

        assertThrows(NotFoundException.class, () -> admin.setTeamMembership(ORG, new PersonId(99), new TeamId(1), TeamRole.DANCER, true));
        assertThrows(NotFoundException.class, () -> admin.setTeamMembership(ORG, id, new TeamId(99), TeamRole.DANCER, true));
        assertThrows(ForbiddenException.class, () -> admin.setTeamMembership(P01, id, new TeamId(1), TeamRole.DANCER, true));
    }

    @Test
    void anEventIsCreatedWithAVenueFoundByTheBackendAndShownToTheRegistration() {
        EventId id = admin.createEvent(ORG, new EventDetails("Spring Cup", HALL));
        Versioned<EventData> read = admin.event(id);
        assertEquals(0, read.version());
        assertEquals("Spring Cup", read.value().name());
        assertEquals(HALL.address(), read.value().venue().address());
        assertEquals(new BigDecimal("48.12346"), read.value().venue().latitude());     // five decimals are stored

        // an event without competitions is not offered yet; with one it is, and the planner can load it
        assertEquals(1, new PostgresRegistrationRepository(db).events(P01).size());
        admin.addCompetition(ORG, id, new NewCompetition(new TeamId(1), START, END, false));
        assertEquals(2, new PostgresRegistrationRepository(db).events(P01).size());
        assertEquals(HALL.address(), new PostgresPlanningRepository(db).loadEvent("Spring Cup").location().name());
    }

    @Test
    void existingVenuesAreShownByTheirName() {
        assertEquals("Venue Ulm", admin.event(new EventId(1)).value().venue().address());
    }

    @Test
    void eventsAreValidatedAndOnlyManagedByThoseWhoMay() {
        assertEquals("name", assertThrows(ValidationException.class, () -> admin.createEvent(ORG, new EventDetails("Test Event", HALL))).field());
        assertEquals("name", assertThrows(ValidationException.class, () -> admin.createEvent(ORG, new EventDetails(" ", HALL))).field());
        assertEquals("venue.latitude", assertThrows(ValidationException.class,
                () -> admin.createEvent(ORG, new EventDetails("X", new Place("Nowhere", new BigDecimal("95"), BigDecimal.ONE)))).field());
        assertThrows(ForbiddenException.class, () -> admin.createEvent(P01, new EventDetails("X", HALL)));
        assertThrows(ForbiddenException.class, () -> admin.createEvent(OB, new EventDetails("X", HALL)));     // scoped organizer
        assertThrows(NotFoundException.class, () -> admin.event(new EventId(99)));
    }

    @Test
    void anEventIsChangedWithItsVersion() {
        Versioned<EventData> changed = admin.updateEvent(ORG, new EventId(1), new EventDetails("Renamed", HALL), 0);
        assertEquals(1, changed.version());
        assertEquals("Renamed", changed.value().name());
        assertEquals(HALL.address(), new PostgresPlanningRepository(db).loadEvent("Renamed").location().name());   // the planner sees the new venue
        assertThrows(IllegalArgumentException.class, () -> new PostgresPlanningRepository(db).loadEvent("Test Event"));
        assertThrows(ConflictException.class, () -> admin.updateEvent(ORG, new EventId(1), new EventDetails("Again", HALL), 0));
        EventId other = admin.createEvent(ORG, new EventDetails("Other", HALL));
        assertEquals("name", assertThrows(ValidationException.class, () -> admin.updateEvent(ORG, other, new EventDetails("Renamed", HALL), 0)).field());
        admin.updateEvent(ORG, other, new EventDetails("Other", HALL), 0);                      // keeping its own name is fine
        assertThrows(NotFoundException.class, () -> admin.updateEvent(ORG, new EventId(99), new EventDetails("Y", HALL), 0));
    }

    @Test
    void competitionsAreAddedWithTheTeamAsLineup() throws Exception {
        EventId event = admin.createEvent(ORG, new EventDetails("Spring Cup", HALL));
        CompetitionId id = admin.addCompetition(ORG, event, new NewCompetition(new TeamId(1), START, END, true));
        // team A has the dancers P01 and P02 and the coach P3
        assertEquals("3", scalar("SELECT count(*) FROM competition_person WHERE competition = " + id.value()));
        assertEquals("4", scalar("SELECT nominated_by FROM competition_person WHERE competition = " + id.value() + " LIMIT 1"));
        CompetitionId empty = admin.addCompetition(ORG, event, new NewCompetition(new TeamId(2), START, END, false));
        assertEquals("0", scalar("SELECT count(*) FROM competition_person WHERE competition = " + empty.value()));

        List<Versioned<CompetitionData>> all = admin.competitions(event);
        assertEquals(2, all.size());
        assertEquals(new TeamId(1), all.get(0).value().team());
        assertEquals(START, all.get(0).value().startsAt());
        assertEquals(0, all.get(0).version());
    }

    @Test
    void competitionsAreValidatedChangedAndDeleted() throws Exception {
        EventId event = admin.createEvent(ORG, new EventDetails("Spring Cup", HALL));
        assertEquals("endsAt", assertThrows(ValidationException.class, () -> admin.addCompetition(ORG, event, new NewCompetition(new TeamId(1), END, START, false))).field());
        assertEquals("team", assertThrows(ValidationException.class, () -> admin.addCompetition(ORG, event, new NewCompetition(new TeamId(99), START, END, false))).field());
        assertThrows(NotFoundException.class, () -> admin.addCompetition(ORG, new EventId(99), new NewCompetition(new TeamId(1), START, END, false)));
        assertThrows(ForbiddenException.class, () -> admin.addCompetition(P01, event, new NewCompetition(new TeamId(1), START, END, false)));

        CompetitionId id = admin.addCompetition(ORG, event, new NewCompetition(new TeamId(1), START, END, true));
        Versioned<CompetitionData> moved = admin.updateCompetitionTimes(ORG, id, START.plusHours(1), END.plusHours(1), 0);
        assertEquals(1, moved.version());
        assertEquals(START.plusHours(1), moved.value().startsAt());
        assertThrows(ConflictException.class, () -> admin.updateCompetitionTimes(ORG, id, START, END, 0));
        assertEquals("endsAt", assertThrows(ValidationException.class, () -> admin.updateCompetitionTimes(ORG, id, END, START, 1)).field());

        assertThrows(ConflictException.class, () -> admin.deleteCompetition(ORG, id, 0));
        admin.deleteCompetition(ORG, id, 1);
        assertEquals(List.of(), admin.competitions(event));
        assertEquals("0", scalar("SELECT count(*) FROM competition_person WHERE competition = " + id.value()));   // the lineup went with it
        assertThrows(NotFoundException.class, () -> admin.deleteCompetition(ORG, id, 1));
    }

    @Test
    void whatPeopleAnsweredForCannotBeDeleted() {
        new PostgresRegistrationRepository(db).saveAvailability(P01, new CompetitionId(1), new Availability(Answer.YES, Optional.empty()), null);
        assertEquals("competition", assertThrows(ValidationException.class, () -> admin.deleteCompetition(ORG, new CompetitionId(1), 0)).field());
        assertEquals("event", assertThrows(ValidationException.class, () -> admin.deleteEvent(ORG, new EventId(1), 0)).field());
        assertEquals(3, admin.competitions(new EventId(1)).size());                              // nothing was deleted
    }

    @Test
    void anEventWithoutAnswersIsDeletedWithItsCompetitionsAndLineups() throws Exception {
        assertThrows(ConflictException.class, () -> admin.deleteEvent(ORG, new EventId(1), 5));
        admin.deleteEvent(ORG, new EventId(1), 0);
        assertThrows(NotFoundException.class, () -> admin.event(new EventId(1)));
        assertEquals("0", scalar("SELECT count(*) FROM competition"));
        assertEquals("0", scalar("SELECT count(*) FROM competition_person"));
        assertThrows(ForbiddenException.class, () -> admin.deleteEvent(P01, new EventId(1), 0));
    }

    @Test
    void theNewPermissionsBelongToOrganizerAndAdminOnly() {
        var roles = new PostgresManagementRepository(db).roles();
        for (var role : roles) {
            boolean expected = !role.name().equals("coach");
            assertEquals(expected, role.permissions().contains(de.mee02.dance.complan.registration.api.Permission.EVENTS_MANAGE), role.name());
            assertEquals(expected, role.permissions().contains(de.mee02.dance.complan.registration.api.Permission.PEOPLE_MANAGE), role.name());
        }
    }
}
