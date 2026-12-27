package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.postgres.repository.PostgresManagementRepository;
import de.mee02.dance.complan.postgres.repository.PostgresPlanningRepository;
import de.mee02.dance.complan.postgres.repository.PostgresRegistrationRepository;
import de.mee02.dance.complan.registration.api.Answer;
import de.mee02.dance.complan.registration.api.Availability;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.ConflictException;
import de.mee02.dance.complan.registration.api.EventAnswer;
import de.mee02.dance.complan.registration.api.EventClosedException;
import de.mee02.dance.complan.registration.api.EventForm;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.EventSummary;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.ValidationException;
import de.mee02.dance.complan.registration.api.Versioned;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Event 1 has the competitions 1 and 2 of team A and 3 of team B. */
public class TestPostgresRegistrationRepository {
    private static final PersonId P01 = new PersonId(1), P02 = new PersonId(2), ADM = new PersonId(5);
    private static final EventId EVENT = new EventId(1);

    private DataSource db;
    private PostgresRegistrationRepository repository;
    private PostgresManagementRepository management;

    @BeforeEach
    void database() throws Exception {
        db = TestDatabase.seeded();
        repository = new PostgresRegistrationRepository(db);
        management = new PostgresManagementRepository(db);
    }

    private static EventAnswer answer(boolean overnight, boolean hotel) {
        return new EventAnswer(false, overnight, hotel, true, true, Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void listsOpenEventsWithTheStateOfThePerson() {
        List<EventSummary> events = repository.events(P01);
        assertEquals(1, events.size());
        EventSummary event = events.get(0);
        assertEquals("Test Event", event.name());
        assertEquals("Venue Ulm", event.venue());
        assertTrue(event.open());
        assertFalse(event.answered());
        assertEquals(Optional.empty(), event.deadline());

        repository.saveEventAnswer(P01, EVENT, answer(false, false), null);
        assertTrue(repository.events(P01).get(0).answered());
        assertFalse(repository.events(P02).get(0).answered());
    }

    @Test
    void eventsInThePastAreNotListed() throws Exception {
        TestDatabase.execute(db, "UPDATE competition SET starts_at = '2020-01-01 10:00', ends_at = '2020-01-01 12:00'");
        assertEquals(List.of(), repository.events(P01));
    }

    @Test
    void theFormShowsTheCompetitionsWithTheOwnAnswersAndTheLineup() {
        repository.saveAvailability(P02, new CompetitionId(3), new Availability(Answer.MAYBE, Optional.of("exam")), null);
        EventForm form = repository.form(P02, EVENT);
        assertEquals(3, form.competitions().size());
        assertEquals(List.of(1L, 3L, 2L), form.competitions().stream().map(c -> c.id().value()).toList());   // by start time
        assertTrue(form.competitions().get(0).inLineup());                                     // P02 is in competition 1
        assertFalse(form.competitions().get(1).inLineup());
        // anybody may answer for any competition, also one of another team
        assertEquals(Answer.MAYBE, form.competitions().get(1).availability().orElseThrow().value().answer());
        assertEquals(Optional.of("exam"), form.competitions().get(1).availability().orElseThrow().value().comment());
        assertTrue(form.competitions().get(0).availability().isEmpty());
        assertTrue(form.answer().isEmpty());
        assertThrows(NotFoundException.class, () -> repository.form(P02, new EventId(99)));
    }

    @Test
    void anAnswerIsCreatedThenChangedWithItsVersion() {
        Versioned<EventAnswer> created = repository.saveEventAnswer(P01, EVENT, answer(true, true), null);
        assertEquals(0, created.version());
        assertThrows(ConflictException.class, () -> repository.saveEventAnswer(P01, EVENT, answer(false, false), null));   // exists

        Versioned<EventAnswer> changed = repository.saveEventAnswer(P01, EVENT,
                new EventAnswer(true, false, false, false, true, Optional.empty(), Optional.empty(), Optional.of("late")), 0);
        assertEquals(1, changed.version());
        EventAnswer stored = repository.form(P01, EVENT).answer().orElseThrow().value();
        assertTrue(stored.providesCar() && !stored.staysOvernight() && !stored.travelsThereWithTeam());
        assertEquals(Optional.of("late"), stored.comment());
        assertThrows(ConflictException.class, () -> repository.saveEventAnswer(P01, EVENT, answer(false, false), 0));      // stale
        assertThrows(NotFoundException.class, () -> repository.saveEventAnswer(P02, EVENT, answer(false, false), 0));      // none yet
    }

    @Test
    void aHotelNeedsAnOvernightStay() {
        var e = assertThrows(ValidationException.class, () -> repository.saveEventAnswer(P01, EVENT, answer(false, true), null));
        assertEquals("needsHotel", e.field());
    }

    @Test
    void freeAddressesBecomePlacesAndAreReused() throws Exception {
        Place home = new Place("Hauptstrasse 5, Waldbronn", new BigDecimal("48.9301234"), new BigDecimal("8.4301234"));
        EventAnswer a = new EventAnswer(false, false, false, true, true, Optional.of(home), Optional.of(home), Optional.empty());
        EventAnswer stored = repository.saveEventAnswer(P01, EVENT, a, null).value();
        assertEquals(new BigDecimal("48.93012"), stored.comingFrom().orElseThrow().latitude());
        repository.saveEventAnswer(P02, EVENT, a, null);

        EventAnswer read = repository.form(P02, EVENT).answer().orElseThrow().value();
        assertEquals("Hauptstrasse 5, Waldbronn", read.comingFrom().orElseThrow().address());
        assertEquals(new BigDecimal("8.43012"), read.goingTo().orElseThrow().longitude());
        // one place for the same words and position, and a second for the same words somewhere else
        assertEquals("1", count("SELECT count(*) FROM place WHERE address = 'Hauptstrasse 5, Waldbronn'"));
        Place elsewhere = new Place("Hauptstrasse 5, Waldbronn", new BigDecimal("50"), new BigDecimal("8"));
        repository.saveEventAnswer(ADM, EVENT, new EventAnswer(false, false, false, true, true, Optional.of(elsewhere), Optional.empty(), Optional.empty()), null);
        assertEquals("2", count("SELECT count(*) FROM place WHERE address = 'Hauptstrasse 5, Waldbronn'"));

        // and the planner reads them as locations
        Event event = new PostgresPlanningRepository(db).loadEvent("Test Event");
        var p = event.participations().stream().filter(x -> x.person().name().equals("P01")).findFirst().orElseThrow();
        assertEquals("Hauptstrasse 5, Waldbronn", p.comingFrom().name());
    }

    private String count(String sql) throws Exception {
        try (var c = db.getConnection(); var st = c.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    @Test
    void availabilityIsCreatedAndChangedWithItsVersion() {
        CompetitionId competition = new CompetitionId(1);
        assertEquals(0, repository.saveAvailability(P01, competition, new Availability(Answer.YES, Optional.empty()), null).version());
        assertThrows(ConflictException.class, () -> repository.saveAvailability(P01, competition, new Availability(Answer.NO, Optional.empty()), null));
        assertEquals(1, repository.saveAvailability(P01, competition, new Availability(Answer.NO, Optional.of("ill")), 0).version());
        assertThrows(ConflictException.class, () -> repository.saveAvailability(P01, competition, new Availability(Answer.YES, Optional.empty()), 0));
        assertEquals(Answer.NO, repository.form(P01, EVENT).competitions().get(0).availability().orElseThrow().value().answer());
        assertThrows(NotFoundException.class, () -> repository.saveAvailability(P01, new CompetitionId(99), new Availability(Answer.YES, Optional.empty()), null));
    }

    @Test
    void nothingChangesWhileThePlanIsLockedUntilItIsUnlocked() {
        repository.saveEventAnswer(P01, EVENT, answer(false, false), null);
        management.setPlanLocked(ADM, EVENT, true);
        assertFalse(repository.events(P01).get(0).open());
        assertThrows(EventClosedException.class, () -> repository.saveEventAnswer(P01, EVENT, answer(true, false), 0));
        assertThrows(EventClosedException.class, () -> repository.saveEventAnswer(P02, EVENT, answer(false, false), null));
        assertThrows(EventClosedException.class, () -> repository.saveAvailability(P01, new CompetitionId(1), new Availability(Answer.NO, Optional.empty()), null));

        management.setPlanLocked(ADM, EVENT, false);
        assertEquals(1, repository.saveEventAnswer(P01, EVENT, answer(true, false), 0).version());
    }

    @Test
    void nothingChangesAfterTheDeadlineUntilItIsMoved() {
        management.setDeadline(ADM, EVENT, Optional.of(Instant.now().minusSeconds(60)));
        assertThrows(EventClosedException.class, () -> repository.saveEventAnswer(P01, EVENT, answer(false, false), null));
        assertEquals(Optional.of(true), Optional.of(repository.events(P01).get(0).deadline().isPresent()));

        management.setDeadline(ADM, EVENT, Optional.of(Instant.now().plusSeconds(3600)));
        assertTrue(repository.events(P01).get(0).open());
        repository.saveEventAnswer(P01, EVENT, answer(false, false), null);
        management.setDeadline(ADM, EVENT, Optional.empty());
        assertEquals(Optional.empty(), repository.events(P01).get(0).deadline());
    }
}
