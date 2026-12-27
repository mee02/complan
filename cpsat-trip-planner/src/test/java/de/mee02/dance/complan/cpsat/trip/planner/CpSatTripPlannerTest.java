package de.mee02.dance.complan.cpsat.trip.planner;

import de.mee02.dance.complan.model.Competition;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Team;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CpSatTripPlannerTest {
    private static Person person(String name, Set<PrivateCar> cars) {
        return new Person(name, cars, LocalDate.of(2000, 1, 1), LocalDate.of(2018, 1, 1), StadtmobilCar.Type.H, 5);
    }

    @Test
    void reportsStatusAndCostsOfTheOptimalPlan() {
        Set<PrivateCar> cars = new HashSet<>();
        Person a = person("A", cars);
        cars.add(new PrivateCar(a, 4));
        Person b = person("B", Set.of());
        Person c = person("C", Set.of());

        Event event = new Event(
                new Location("Venue", BigDecimal.valueOf(48.4), BigDecimal.valueOf(9.9)),
                Set.of(new Participation(a, true, false, false, true, true),
                        new Participation(b, false, false, false, true, true),
                        new Participation(c, false, false, false, true, true)),
                Set.of(new Competition(new Team('A', Set.of(a, b, c), Set.of()), Set.of(a, b, c),
                        LocalDateTime.parse("2026-01-31T10:00:00"), LocalDateTime.parse("2026-01-31T18:00:00"))));

        var plan = new CpSatTripPlanner(BigDecimal.valueOf(180)).plan(event, Set::of);

        assertEquals(CpSatTripPlanner.Status.OPTIMAL, plan.status());
        assertEquals(2, plan.trips().size());                      // A drives everybody there and back
        assertEquals(0, BigDecimal.valueOf(50).compareTo(plan.costs()), plan.costs().toPlainString()); // 2 x 100 km x 0.25
        assertEquals(plan.costs(), plan.lowerBound());
        plan.trips().forEach(trip -> assertEquals(Set.of(a, b, c), trip.passengers()));
    }

    /** A drives B and C with the given cars of A; every route is 100 km. */
    private static CpSatTripPlanner.Plan planWithCarsOfA(java.util.function.Function<Person, Set<PrivateCar>> carsOfA) {
        Set<PrivateCar> cars = new HashSet<>();
        Person a = person("A", cars);
        cars.addAll(carsOfA.apply(a));
        Person b = person("B", Set.of());
        Person c = person("C", Set.of());
        Event event = new Event(
                new Location("Venue", BigDecimal.valueOf(48.4), BigDecimal.valueOf(9.9)),
                Set.of(new Participation(a, true, false, false, true, true),
                        new Participation(b, false, false, false, true, true),
                        new Participation(c, false, false, false, true, true)),
                Set.of(new Competition(new Team('A', Set.of(a, b, c), Set.of()), Set.of(a, b, c),
                        LocalDateTime.parse("2026-01-31T10:00:00"), LocalDateTime.parse("2026-01-31T18:00:00"))));
        return new CpSatTripPlanner(BigDecimal.valueOf(180)).plan(event, Set::of);
    }

    @Test
    void anElectricCarWithTooShortARangeIsNotUsed() {
        var plan = planWithCarsOfA(a -> Set.of(PrivateCar.electric(a, 4, 99), new PrivateCar(a, 4)));
        assertEquals(CpSatTripPlanner.Status.OPTIMAL, plan.status());
        plan.trips().forEach(trip -> assertFalse(((PrivateCar) trip.car()).electric()));
    }

    @Test
    void anElectricCarWithEnoughRangeMayBeUsed() {
        var plan = planWithCarsOfA(a -> Set.of(PrivateCar.electric(a, 4, 100)));
        assertEquals(2, plan.trips().size());
        plan.trips().forEach(trip -> assertTrue(((PrivateCar) trip.car()).electric()));
    }

    @Test
    void ofTwoCarsTheOneWithTheLowerPriorityNumberIsPreferred() {
        var plan = planWithCarsOfA(a -> Set.of(new PrivateCar(a, 4).withPriority(2), new PrivateCar(a, 4).withPriority(1)));
        plan.trips().forEach(trip -> assertEquals(1, ((PrivateCar) trip.car()).priority()));
        assertEquals(0, BigDecimal.valueOf(50).compareTo(plan.costs()), plan.costs().toPlainString()); // tie-break not shown
    }
}
