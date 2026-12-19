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
}
