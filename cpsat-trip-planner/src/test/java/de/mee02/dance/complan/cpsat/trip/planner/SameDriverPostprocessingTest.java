package de.mee02.dance.complan.cpsat.trip.planner;

import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Trip;
import de.mee02.dance.complan.model.DriverRequirement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SameDriverPostprocessingTest {
    private static final LocalDate SAT = LocalDate.of(2026, 1, 31);
    private static final LocalDate SUN = LocalDate.of(2026, 2, 1);
    private static final Location KARLSRUHE = Location.SUEDWERK_KARLSRUHE;
    private static final Location ULM = new Location("Ulm", BigDecimal.valueOf(48.38), BigDecimal.valueOf(9.95));
    private static final Location PFORZHEIM = new Location("Pforzheim", BigDecimal.valueOf(48.89), BigDecimal.valueOf(8.69));

    private final Set<Participation> participations = new HashSet<>();

    private Person person(String name) {
        return person(name, LocalDate.of(2000, 1, 1), KARLSRUHE);
    }

    private Person person(String name, LocalDate birthDate, Location goingTo) {
        Person p = new Person(name, Set.of(), birthDate, LocalDate.of(2018, 1, 1), StadtmobilCar.Type.H, 9);
        participations.add(new Participation(p, false, false, false, true, true, KARLSRUHE, goingTo));
        return p;
    }

    private static StadtmobilCar car(String plate) {
        return new StadtmobilCar(9, StadtmobilCar.Type.G, plate);
    }

    private static Trip there(LocalDate date, StadtmobilCar car, Person driver, Person... others) {
        return trip(date, KARLSRUHE, ULM, List.of(), car.drivenBy(driver), driver, others);
    }

    private static Trip back(LocalDate date, StadtmobilCar car, Person driver, Person... others) {
        return trip(date, ULM, KARLSRUHE, List.of(), car.drivenBy(driver), driver, others);
    }

    private static Trip trip(LocalDate date, Location from, Location to, List<Location> vias,
                             de.mee02.dance.complan.model.Car car, Person driver, Person... others) {
        Set<Person> passengers = new HashSet<>(List.of(others));
        passengers.add(driver);
        return new Trip(date, from, vias, to, car, passengers);
    }

    private SameDriverPostprocessing.Result run(Trip... trips) {
        return SameDriverPostprocessing.applyAndReport(Set.of(trips), new Event(ULM, participations, Set.of()));
    }

    private static Trip find(SameDriverPostprocessing.Result result, String plate, boolean there) {
        return result.trips().stream()
                .filter(t -> t.car() instanceof StadtmobilCar sm && sm.plate().equals(plate) && t.to().equals(ULM) == there)
                .findFirst().orElseThrow();
    }

    @Test
    void originalDriverRidesBackInTheSameCar() {
        Person d = person("D"), e = person("E"), x = person("X");
        var result = run(there(SAT, car("A"), d, x), back(SAT, car("A"), e, d, x));

        assertEquals(d, find(result, "A", false).car().driver());
        assertEquals(Set.of(d, e, x), find(result, "A", false).passengers());
        assertTrue(result.unresolved().isEmpty());
    }

    @Test
    void originalDriverRidesBackInAnotherCar() {
        Person d = person("D"), e = person("E"), p = person("P"), x = person("X");
        PrivateCar pCar = new PrivateCar(p, 4);
        var result = run(there(SAT, car("A"), d, x),
                back(SAT, car("A"), e, x),
                trip(SAT, ULM, KARLSRUHE, List.of(), pCar, p, d));

        assertEquals(d, find(result, "A", false).car().driver());
        assertEquals(Set.of(d, x), find(result, "A", false).passengers());
        Trip privateTrip = result.trips().stream().filter(t -> t.car() instanceof PrivateCar).findFirst().orElseThrow();
        assertEquals(Set.of(p, e), privateTrip.passengers());
        assertTrue(result.unresolved().isEmpty());
    }

    @Test
    void ifTheOriginalDriverDoesNotRideBackTheBackDriverTakesTheWheelThere() {
        // D drives A there and stays overnight; E drives A back and rode there in car B
        Person d = person("D"), e = person("E"), f = person("F"), x = person("X");
        var result = run(there(SAT, car("A"), d, x), there(SAT, car("B"), f, e),
                back(SAT, car("A"), e, x), back(SAT, car("B"), f));

        assertEquals(e, find(result, "A", true).car().driver());
        assertEquals(Set.of(e, x), find(result, "A", true).passengers());
        assertEquals(f, find(result, "B", true).car().driver());
        assertEquals(Set.of(f, d), find(result, "B", true).passengers());
        assertTrue(result.unresolved().isEmpty());
    }

    @Test
    void isReportedWhenNobodyCanBePutBehindTheWheel() {
        Person d = person("D"), e = person("E"), x = person("X");
        var result = run(there(SAT, car("A"), d, x), back(SAT, car("A"), e, x));

        assertEquals(1, result.unresolved().size());
        assertTrue(result.unresolved().getFirst().contains("does not travel back"), result.unresolved().getFirst());
        assertTrue(result.unresolved().getFirst().contains("does not travel there"), result.unresolved().getFirst());
        assertEquals(e, find(result, "A", false).car().driver());
    }

    @Test
    void ownersKeepDrivingTheirPrivateCars() {
        Person d = person("D"), e = person("E"), x = person("X");
        PrivateCar dCar = new PrivateCar(d, 4);
        var result = run(there(SAT, car("A"), d, x), back(SAT, car("A"), e, x),
                trip(SAT, ULM, KARLSRUHE, List.of(), dCar, d));

        assertEquals(e, find(result, "A", false).car().driver());
        assertTrue(result.unresolved().getFirst().contains("own private car"), result.unresolved().getFirst());
    }

    @Test
    void doesNotPutSomebodyBehindTheWheelWhoIsNotAllowedToDriveTheCar() {
        Person d = person("D", LocalDate.of(2005, 1, 1), KARLSRUHE), e = person("E"), x = person("X");
        StadtmobilCar restricted = car("A").requiring(DriverRequirement.FROM_25_PLUS_2);
        var result = run(there(SAT, restricted, e, x), back(SAT, restricted, e, d, x));
        // E drove there and D (21 years old) back? the other way round: D must not take the wheel
        var tooYoung = run(there(SAT, restricted, d, x), back(SAT, restricted, e, d, x));

        assertEquals(e, find(tooYoung, "A", false).car().driver());
        assertTrue(tooYoung.unresolved().getFirst().contains("not allowed"), tooYoung.unresolved().getFirst());
        assertTrue(result.unresolved().isEmpty());
    }

    @Test
    void doesNotMoveSomebodyIntoACarThatMissesTheirStop() {
        Person d = person("D", LocalDate.of(2000, 1, 1), PFORZHEIM), e = person("E"), p = person("P");
        PrivateCar pCar = new PrivateCar(p, 4);
        // D wants to get off in Pforzheim; only the private car stops there, car A drives straight back
        var result = run(there(SAT, car("A"), d), back(SAT, car("A"), e),
                trip(SAT, ULM, KARLSRUHE, List.of(PFORZHEIM), pCar, p, d));

        assertEquals(e, find(result, "A", false).car().driver());
        assertTrue(result.unresolved().getFirst().contains("stop"), result.unresolved().getFirst());
    }

    @Test
    void doesNotTakeTheWheelFromSomebodyWhoDrivesAnotherRentalBothWays() {
        // D drove A there but drives B back (B there: D as well); A is driven back by E
        Person d = person("D"), e = person("E"), f = person("F");
        var result = run(there(SAT, car("A"), d), there(SAT, car("B"), f),
                back(SAT, car("A"), e), back(SAT, car("B"), d));
        // D drives B back, but did not drive B there (F did): D may take over A and E takes over B
        assertEquals(d, find(result, "A", false).car().driver());
        assertEquals(e, find(result, "B", false).car().driver());

        // now D drives B both ways: A's driver cannot change on the way back (D is busy), there is nobody else
        var busy = run(there(SAT, car("A"), d), there(SAT, car("B"), d, f), back(SAT, car("A"), e), back(SAT, car("B"), d));
        assertEquals(e, find(busy, "A", false).car().driver());
        assertTrue(busy.unresolved().getFirst().contains("already drives another rental"), busy.unresolved().getFirst());
    }

    @Test
    void pairsTheUsesOfOneCarByDate() {
        // car A is rented on Saturday and on Sunday; the pairs are Saturday there/back and Sunday there/back
        Person d = person("D"), e = person("E");
        var result = run(there(SAT, car("A"), d), back(SAT, car("A"), e, d),
                there(SUN, car("A"), e), back(SUN, car("A"), d, e));

        assertEquals(4, result.trips().size());
        assertEquals(d, driver(result, SAT, false));
        assertEquals(e, driver(result, SUN, false));
        assertTrue(result.unresolved().isEmpty());
    }

    private static Person driver(SameDriverPostprocessing.Result result, LocalDate date, boolean there) {
        return result.trips().stream()
                .filter(t -> t.date().equals(date) && t.to().equals(ULM) == there)
                .findFirst().orElseThrow().car().driver();
    }
}
