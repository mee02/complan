package de.mee02.dance.complan.cpsat.trip.planner;

import de.mee02.dance.complan.model.Car;
import de.mee02.dance.complan.model.Competition;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.Repository;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Team;
import de.mee02.dance.complan.model.Trip;
import de.mee02.dance.complan.model.TripPlanner;
import org.apache.commons.lang3.tuple.Pair;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** The example scenario: two competitions in Ulm, the club's Stadtmobil cars and the team. */
public final class ExampleScenario {
    private ExampleScenario() {
    }

    /** Placeholder until real data is available: an adult who has held a licence for years (meets every car's requirement). */
    private static final LocalDate BIRTH_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate LICENSE_DATE = LocalDate.of(2018, 1, 1);

    /** The example scenario: two competitions in Ulm. */
    public static Event exampleEvent() {
        Location ulm = new Location("Kuhberghalle Ulm", BigDecimal.valueOf(4838330418854247L, 14),
                BigDecimal.valueOf(9956818640084782L, 15));

        Set<PrivateCar> p03Cars = new HashSet<>();
        Set<PrivateCar> p04Cars = new HashSet<>();
        Set<PrivateCar> p09Cars = new HashSet<>();
        Set<PrivateCar> p10Cars = new HashSet<>();
        Set<PrivateCar> p11Cars = new HashSet<>();
        Set<PrivateCar> p17Cars = new HashSet<>();
        Set<PrivateCar> p21Cars = new HashSet<>();
        Set<PrivateCar> p22Cars = new HashSet<>();
        Set<PrivateCar> p23Cars = new HashSet<>();
        Set<PrivateCar> p24Cars = new HashSet<>();
        Set<PrivateCar> p25Cars = new HashSet<>();
        Set<PrivateCar> p26Cars = new HashSet<>();
        Set<PrivateCar> p27Cars = new HashSet<>();
        Set<PrivateCar> p28Cars = new HashSet<>();
        Set<PrivateCar> p32Cars = new HashSet<>();
        Set<PrivateCar> p33Cars = new HashSet<>();
        Set<PrivateCar> p35Cars = new HashSet<>();

        Person p01 = new Person("Person 01", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 9);
        Person p02 = new Person("Person 02", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p03 = new Person("Person 03", p03Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p03Cars.add(new PrivateCar(p03, 4));
        Person p04 = new Person("Person 04", p04Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p04Cars.add(new PrivateCar(p04, 4));
        Person p05 = new Person("Person 05", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 9);
        Person p06 = new Person("Person 06", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p07 = new Person("Person 07", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p08 = new Person("Person 08", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p09 = new Person("Person 09", p09Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p09Cars.add(new PrivateCar(p09, 4));
        Person p10 = new Person("Person 10", p10Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p10Cars.add(new PrivateCar(p10, 4));
        Person p11 = new Person("Person 11", p11Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p11Cars.add(new PrivateCar(p11, 4));
        Person p12 = new Person("Person 12", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p13 = new Person("Person 13", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p14 = new Person("Person 14", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p15 = new Person("Person 15", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p16 = new Person("Person 16", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p17 = new Person("Person 17", p17Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p17Cars.add(new PrivateCar(p17, 4));
        Person p18 = new Person("Person 18", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p19 = new Person("Person 19", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p20 = new Person("Person 20", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p21 = new Person("Person 21", p21Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p21Cars.add(new PrivateCar(p21, 4));
        Person p22 = new Person("Person 22", p22Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p22Cars.add(new PrivateCar(p22, 4));
        Person p23 = new Person("Person 23", p23Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p23Cars.add(new PrivateCar(p23, 4));
        Person p24 = new Person("Person 24", p24Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p24Cars.add(new PrivateCar(p24, 4));
        Person p25 = new Person("Person 25", p25Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p25Cars.add(new PrivateCar(p25, 4));
        Person p26 = new Person("Person 26", p26Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p26Cars.add(new PrivateCar(p26, 4));
        Person p27 = new Person("Person 27", p27Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p27Cars.add(new PrivateCar(p27, 6));
        Person p28 = new Person("Person 28", p28Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p28Cars.add(new PrivateCar(p28, 4));
        Person p29 = new Person("Person 29", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p30 = new Person("Person 30", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p31 = new Person("Person 31", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p32 = new Person("Person 32", p32Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 9);
        p32Cars.add(new PrivateCar(p32, 4));
        Person p33 = new Person("Person 33", p33Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p33Cars.add(new PrivateCar(p33, 4));
        Person p34 = new Person("Person 34", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p35 = new Person("Person 35", p35Cars, BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        p35Cars.add(new PrivateCar(p35, 4));
        Person p36 = new Person("Person 36", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);
        Person p37 = new Person("Person 37", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 9);
        Person p38 = new Person("Person 38", Set.of(), BIRTH_DATE, LICENSE_DATE, StadtmobilCar.Type.H, 5);

        Location pforzheim = new Location("TEST Pforzheim",
                BigDecimal.valueOf(4889362094119912L, 14),
                BigDecimal.valueOf(8695519180261051L, 15));

        Set<Participation> participations = Set.of(
                new Participation(p01, false, true, true, true, true),
                new Participation(p02, false, true, true, true, true),
                new Participation(p05, false, true, true, true, true),
                new Participation(p07, false, true, true, true, true),
                new Participation(p09, false, true, false, false, true),
                new Participation(p10, true, true, false, false, true),
                new Participation(p12, false, true, true, true, true),
                new Participation(p13, false, true, true, true, true),
                new Participation(p15, false, true, true, true, true),
                new Participation(p16, false, true, true, true, true),
                new Participation(p17, true, false, false, true, true),
                new Participation(p27, false, false, false, true, true),
                new Participation(p31, false, true, true, true, true),
                new Participation(p32, false, true, true, true, true),
                new Participation(p38, false, true, true, false, true),
                new Participation(p25, false, true, true, true, true),
                new Participation(p04, false, true, true, true, true),
                new Participation(p24, true, false, false, true, true),
                new Participation(p03, true, false, false, true, false),
                new Participation(p06, false, false, false, true, true),
                new Participation(p14, false, false, false, true, true),
                new Participation(p21, true, false, false, true, true),
                new Participation(p29, false, false, false, false, false),
                new Participation(p18, false, false, false, true, true),
                new Participation(p37, false, false, false, true, true),
                new Participation(p33, false, false, false, true, false),
                new Participation(p34, false, false, false, true, false, pforzheim, pforzheim),
                new Participation(p26, true, false, false, true, false),
                new Participation(p28, true, false, false, true, true),
                new Participation(p23, false, false, false, false, false),
                new Participation(p35, true, false, false, true, true),
                new Participation(p30, false, false, false, false, false),
                new Participation(p19, false, false, false, true, true)
        );

        Team bTeam = new Team(
                'B',
                Set.of(p03, p06, p11, p18, p19, p21, p22, p33, p25, p26, p28, p29, p34, p35, p36, p37, p38),
                Set.of(p05, p02, p10, p09)
        );

        Team aTeam = new Team(
                'A',
                Set.of(p01, p02, p04, p05, p07, p08, p12, p13, p14, p15, p16, p17, p20, p23, p24, p27, p30, p31, p32),
                Set.of(p10, p09)
        );

        Competition landesliga = new Competition(
                bTeam,
                Set.of(p03, p06, p18, p19, p21, p33, p25, p26, p28, p29, p34, p35, p36, p37, p38, p01, p02, p05, p07, p09, p10,
                        p16, p31, p32, p12, p13, p15, p04),
                LocalDateTime.parse("2026-01-31T08:30:00"),
                LocalDateTime.parse("2026-01-31T18:15:00")
        );

        Competition oberliga = new Competition(
                aTeam,
                Set.of(p01, p02, p04, p05, p07, p08, p12, p13, p14, p15, p16, p17, p23, p24, p27, p30, p31, p32, p10, p09, p38, p25),
                LocalDateTime.parse("2026-02-01T10:00:00"),
                LocalDateTime.parse("2026-02-01T17:45:00")
        );

        Set<Competition> competitions = Set.of(
                landesliga,
                oberliga
        );

        return new Event(
                ulm,
                participations,
                competitions
        );
    }


}
