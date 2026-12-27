package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.model.Competition;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.postgres.repository.PostgresPlanningRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Everything in the database is invented. */
public class TestPostgresPlanningRepository {
    private static PostgresPlanningRepository repository;
    private static Event event;

    @BeforeAll
    static void load() throws Exception {
        var db = TestDatabase.seeded();
        TestDatabase.execute(db, """
                INSERT INTO participation (event, person, provides_car, stays_overnight, needs_hotel, travels_there_with_team,
                                           travels_back_with_team, coming_from, going_to) VALUES
                    (1, 1, false, true, true, true, true, NULL, NULL),
                    (1, 2, false, false, false, false, true, 2, 2),
                    (1, 3, true, false, false, true, true, NULL, NULL);
                """);
        repository = new PostgresPlanningRepository(db);
        event = repository.loadEvent("Test Event");
    }

    private static Person person(String name) {
        return event.participations().stream().map(Participation::person)
                .filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    private static Participation participation(String name) {
        return event.participations().stream().filter(p -> p.person().name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void loadsTheVenue() {
        assertEquals("Venue Ulm", event.location().name());
        assertEquals(0, event.location().latitude().compareTo(new java.math.BigDecimal("48.38333")));
    }

    @Test
    void identifiesPeopleByTheirShortNameWithoutPadding() {
        assertEquals(Set.of("P01", "P02", "P3"), event.participations().stream()
                .map(p -> p.person().name()).collect(Collectors.toSet()));
    }

    @Test
    void loadsFirstAndLastNameButTheyAreNotThePersonsIdentity() {
        Person p = person("P01");
        assertEquals("Erika", p.firstName());
        assertEquals("Mustermann", p.lastName());
        assertFalse(p.toString().contains("Mustermann"));
    }

    @Test
    void loadsLicenceComfortAndHome() {
        Person p01 = person("P01");
        assertEquals(Optional.of(LocalDate.of(2018, 3, 4)), p01.licenseSince());
        assertEquals(StadtmobilCar.Type.G, p01.maxComfortableType());
        assertEquals(9, p01.maxComfortableSeats());
        assertEquals(0, p01.home().orElseThrow().latitude().compareTo(new java.math.BigDecimal("49.005")));
        assertFalse(p01.home().orElseThrow().name().contains("Erika"));

        Person p02 = person("P02");                      // no licence, no home
        assertEquals(Optional.empty(), p02.licenseSince());
        assertEquals(Optional.empty(), p02.home());
        assertFalse(p02.hasLicenseOn(LocalDate.of(2099, 1, 31)));
    }

    @Test
    void loadsPrivateCarsWithRangePriceAndPriority() {
        List<PrivateCar> cars = person("P3").ownedCars().stream().sorted(Comparator.comparing(PrivateCar::priority)).toList();
        assertEquals(2, cars.size());
        PrivateCar combustion = cars.get(0);
        assertEquals(1, combustion.priority());
        assertEquals(5, combustion.seats());
        assertFalse(combustion.electric());
        PrivateCar electric = cars.get(1);
        assertEquals(2, electric.priority());
        assertEquals(Optional.of(200), electric.electricRangeKm());
        assertEquals(0, electric.costsPerKilometer().compareTo(new java.math.BigDecimal("0.20")));
        assertEquals(person("P3"), electric.owner());
    }

    @Test
    void loadsTheCompetitionsWithTheirTeamsAndPeople() {
        assertEquals(3, event.competitions().size());     // two of team A, one of team B
        List<Competition> competitions = event.competitions().stream()
                .filter(c -> c.team().identifier() == 'A')
                .sorted(Comparator.comparing(Competition::startTime)).toList();
        assertEquals(2, competitions.size());
        assertEquals(LocalDateTime.of(2099, 1, 31, 8, 30), competitions.get(0).startTime());
        assertEquals(LocalDateTime.of(2099, 1, 31, 18, 15), competitions.get(0).endTime());
        assertEquals('A', competitions.get(0).team().identifier());
        assertEquals(Set.of(person("P01"), person("P02")), competitions.get(0).team().dancers());
        assertEquals(Set.of(person("P3")), competitions.get(0).team().coaches());
        assertEquals(Set.of(person("P01"), person("P02"), person("P3")), competitions.get(0).people());
        assertEquals(Set.of(person("P01"), person("P3")), competitions.get(1).people());
    }

    @Test
    void loadsHowPeopleTakePart() {
        Participation p01 = participation("P01");
        assertTrue(p01.staysOvernight() && p01.needsHotelForOvernight() && !p01.providesCar());
        assertEquals(Location.SUEDWERK_KARLSRUHE, p01.comingFrom());          // none means Südwerk
        assertEquals(Location.SUEDWERK_KARLSRUHE, p01.goingTo());

        Participation p02 = participation("P02");
        assertFalse(p02.travelsThereWithTeam());
        assertTrue(p02.travelsBackWithTeam());
        assertEquals("Waldbronn", p02.comingFrom().name());
        assertEquals("Waldbronn", p02.goingTo().name());

        assertTrue(participation("P3").providesCar());
    }

    @Test
    void loadsTheStadtmobilTemplates() {
        List<StadtmobilCar> templates = repository.stadtmobilTemplates().getAll().stream()
                .sorted(Comparator.comparing(StadtmobilCar::plate)).toList();
        assertEquals(List.of("T1-G9-1", "T1-G9-2", "T2-D5e-1"), templates.stream().map(StadtmobilCar::plate).toList());
        StadtmobilCar g9 = templates.get(0);
        assertEquals(StadtmobilCar.Type.G, g9.type());
        assertEquals(9, g9.seats());
        assertFalse(g9.electric());
        assertEquals(2, g9.requirement().minLicenseYears());
        assertTrue(templates.get(2).electric());
    }

    @Test
    void anUnknownEventIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> repository.loadEvent("Does not exist"));
    }

    @Test
    void theConnectionSettingsAreRequired() {
        // no user is configured in the tests, and none has a default (unless the developer has set one)
        assumeTrue(System.getenv("COMPLAN_DB_USER") == null && System.getProperty(de.mee02.dance.complan.postgres.repository.Database.USER_KEY) == null);
        var e = assertThrows(IllegalStateException.class, PostgresPlanningRepository::new);
        assertTrue(e.getMessage().contains("COMPLAN_DB_USER"), e.getMessage());
    }

    @Test
    void reportsLineupPeopleWhoHaveNotAnsweredOrCannotCome() throws Exception {
        var db = TestDatabase.seeded();
        TestDatabase.execute(db, """
                INSERT INTO participation (event, person) VALUES (1, 1), (1, 2), (1, 3);
                INSERT INTO competition_availability (competition, person, answer) VALUES (1, 2, 'no'), (1, 1, 'maybe');
                """);
        // P06 is in the lineup of the competition of team B and has not answered; P02 is in a lineup but said no
        assertEquals(List.of(
                        "P02 is in the lineup of the competition of team A at 2099-01-31T08:30 but said they cannot come",
                        "P06 is in the lineup of the competition of team B at 2099-01-31T09:00 but has not answered for the event"),
                new PostgresPlanningRepository(db).warnings("Test Event"));
    }
}
