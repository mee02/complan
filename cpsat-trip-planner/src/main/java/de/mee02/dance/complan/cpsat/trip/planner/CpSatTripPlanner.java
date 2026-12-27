package de.mee02.dance.complan.cpsat.trip.planner;

import com.google.ortools.Loader;
import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.LinearExprBuilder;
import com.google.ortools.sat.Literal;
import de.mee02.dance.complan.model.Car;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.Repository;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Trip;
import de.mee02.dance.complan.model.TripPlanner;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Trip planner based on Google OR-tools' CP-SAT solver, which copes well with the many equivalent drivers
 * and cars. All costs are
 * rounded to whole cents because CP-SAT only knows integers.
 *
 * <p>Differences to the ILP planner: every (trip, via order) option is kept as its own variable, so two drivers
 * with the same origin in the same car no longer collapse into one variable, and the search runs on several
 * threads and stops after a time limit with the best plan found.
 */
public class CpSatTripPlanner implements TripPlanner {
    /** Default for the longest single leg (there or back) an electric car may drive, in km. */
    public static final BigDecimal DEFAULT_MAX_ELECTRIC_LEG_KM = BigDecimal.valueOf(180);

    /** Default time one charging stop on the way takes (fast charging). */
    public static final Duration DEFAULT_CHARGING_STOP = Duration.ofMinutes(30);

    /** Default value of one hour of one person's time, used to price charging stops (EUR). */
    public static final BigDecimal DEFAULT_TIME_VALUE_PER_PERSON_HOUR = BigDecimal.TEN;

    private final BigDecimal maxElectricLegKm;
    private final Duration chargingStop;
    private final BigDecimal timeValuePerPersonHour;
    private Duration timeLimit = Duration.ofSeconds(120);
    private java.util.function.ToIntFunction<Car> usableSeats = Car::seats;
    private static final long TIE_BREAK_CENTS_PER_SEAT = 1;
    /** Of the cars of one owner the one with the lower priority number is preferred: one cent per step. */
    private static final long TIE_BREAK_CENTS_PER_PRIORITY_STEP = 1;
    private boolean overnightSeatLoss = false;
    private boolean sameDriverPostprocessing = true;

    public CpSatTripPlanner() {
        this(DEFAULT_MAX_ELECTRIC_LEG_KM);
    }

    public CpSatTripPlanner(BigDecimal maxElectricLegKm) {
        this(maxElectricLegKm, DEFAULT_CHARGING_STOP, DEFAULT_TIME_VALUE_PER_PERSON_HOUR);
    }

    public CpSatTripPlanner(BigDecimal maxElectricLegKm, Duration chargingStop, BigDecimal timeValuePerPersonHour) {
        this.maxElectricLegKm = maxElectricLegKm;
        this.chargingStop = chargingStop;
        this.timeValuePerPersonHour = timeValuePerPersonHour;
    }

    /** After this time the best plan found so far is returned (default 120 s). */
    public CpSatTripPlanner withTimeLimit(Duration limit) {
        this.timeLimit = limit;
        return this;
    }

    /** Seats that may really be occupied in a car (default: all of them). */
    public CpSatTripPlanner withUsableSeats(java.util.function.ToIntFunction<Car> usableSeats) {
        this.usableSeats = usableSeats;
        return this;
    }

    /**
     * If possible, the person who drove a Stadtmobil car there is put behind the wheel on its way back as well, after
     * the plan is calculated (default: on). See {@link SameDriverPostprocessing}.
     */
    public CpSatTripPlanner withSameDriverPostprocessing(boolean enabled) {
        this.sameDriverPostprocessing = enabled;
        return this;
    }

    /** A Stadtmobil car with more than 6 usable seats that stays overnight has one seat less (luggage). */
    public CpSatTripPlanner withOvernightSeatLoss(boolean enabled) {
        this.overnightSeatLoss = enabled;
        return this;
    }

    /**
     * Seats that are really used in a Stadtmobil car (private cars: all):
     * <ul>
     *   <li>cars with 5 seats only have 4 (the 5th is for luggage / comfort),</li>
     *   <li>cars with 7 seats that are not of class G only have 4,</li>
     *   <li>cars with 9 seats only have 8 (7 if they stay overnight, see {@link #withOvernightSeatLoss}).</li>
     * </ul>
     */
    public static int stadtmobilUsableSeats(Car car) {
        if (!(car instanceof StadtmobilCar sm)) return car.seats();
        if (sm.seats() == 5) return 4;
        if (sm.seats() == 7 && sm.type() != StadtmobilCar.Type.G) return 4;
        if (sm.seats() == 9) return 8;
        return sm.seats();
    }

    /** How good the plan is: proven cheapest, or just the best one found before the time limit. */
    public enum Status {
        OPTIMAL, FEASIBLE
    }

    /**
     * A calculated plan.
     *
     * @param costs      price of the plan in EUR (without the size tie-breaker the solver uses internally)
     * @param lowerBound no plan can be cheaper than this (EUR); equal to {@code costs} if the status is
     *                   {@link Status#OPTIMAL}. Otherwise it is only accurate to a few cents, because the tie-breaker
     *                   of this plan is taken off the solver's bound.
     */
    public record Plan(Set<Trip> trips, Status status, BigDecimal costs, BigDecimal lowerBound) {
    }

    /** A selectable trip (one via order of one base trip). */
    private record Option(Trip trip, BoolVar variable) {
    }

    /** A person sitting in an option. */
    private record Seat(Person person, Option option, BoolVar variable) {
    }

    @Override
    public Set<Trip> calculateTrips(Event event, Repository<StadtmobilCar> stadtmobilCarRepository) {
        return plan(event, stadtmobilCarRepository).trips();
    }

    /** Like {@link #calculateTrips}, but also tells how good the plan is and what it costs. */
    public Plan plan(Event event, Repository<StadtmobilCar> stadtmobilCarRepository) {
        if (event.location().distanceTo(Location.SUEDWERK_KARLSRUHE).signum() <= 0) {
            throw new IllegalStateException("No working DistanceCalculator found (is the osrm-client module on the module path and reachable?)");
        }
        Loader.loadNativeLibraries();

        CpModel model = new CpModel();
        Map<Person, Participation> participationOf = event.participations().stream()
                .collect(Collectors.toMap(Participation::person, p -> p));

        List<Option> there = addOptions(model, "there", event.availableTripsThere(stadtmobilCarRepository), event::requiredViasThere);
        List<Option> back = addOptions(model, "back", event.availableTripsBack(stadtmobilCarRepository), event::requiredViasBack);

        // Larger Stadtmobil cars are cheaper per person, so never use more of them than needed to carry everybody
        int largestCar = stadtmobilCarRepository.getAll().stream().mapToInt(StadtmobilCar::seats).max().orElse(1);
        addStadtmobilCap(model, there, largestCar, event::peopleTravellingThereWithTeamAt);
        addStadtmobilCap(model, back, largestCar, event::peopleTravellingBackWithTeamAt);

        // a car that drives there must also drive back (unless its owner does not travel both ways with the team)
        Set<Car> cars = new HashSet<>();
        there.forEach(o -> cars.add(o.trip().car()));
        back.forEach(o -> cars.add(o.trip().car()));
        for (Car car : cars) {
            if (car instanceof PrivateCar pCar) {
                Participation participation = participationOf.get(pCar.owner());
                if (!participation.travelsThereWithTeam() || !participation.travelsBackWithTeam()) continue;
            }
            LinearExprBuilder expression = LinearExpr.newBuilder();
            there.stream().filter(o -> o.trip().car().equals(car)).forEach(o -> expression.add(o.variable()));
            back.stream().filter(o -> o.trip().car().equals(car)).forEach(o -> expression.addTerm(o.variable(), -1));
            model.addEquality(expression, 0);
        }

        Set<LocalDate> startDates = event.competitions().stream()
                .map(c -> c.startTime().toLocalDate()).collect(Collectors.toSet());
        Set<LocalDate> endDates = event.competitions().stream()
                .map(c -> c.endTime().toLocalDate()).collect(Collectors.toSet());

        List<Seat> seats = new ArrayList<>();
        addPassengers(model, "there", there, startDates, event::peopleTravellingThereWithTeamAt, participationOf,
                (p, t) -> t.from().equals(p.comingFrom()) || t.vias().contains(p.comingFrom()), seats);
        addPassengers(model, "back", back, endDates, event::peopleTravellingBackWithTeamAt, participationOf,
                (p, t) -> t.to().equals(p.goingTo()) || t.vias().contains(p.goingTo()), seats);

        // ---- objective (in cents)
        List<BoolVar> costVariables = new ArrayList<>();
        List<Long> costs = new ArrayList<>();
        for (List<Option> options : List.of(there, back)) {
            for (Option option : options) {
                Trip trip = option.trip();
                if (trip.car() instanceof StadtmobilCar) continue;
                costVariables.add(option.variable());
                BigDecimal price = trip.car().costs(trip.from(), null, trip.vias(), trip.to(), null);
                costs.add(cents(price) + priorityTieBreak(trip.car()));
            }
        }
        addRentals(model, event, there, back, seats, costVariables, costs);
        // time lost charging on the way, paid by everybody on board
        BigDecimal penaltyPerStop = timeValuePerPersonHour
                .multiply(BigDecimal.valueOf(chargingStop.toMinutes()))
                .divide(BigDecimal.valueOf(60), 6, RoundingMode.HALF_UP);
        for (Seat seat : seats) {
            int stops = chargingStops(seat.option().trip());
            if (stops == 0) continue;
            costVariables.add(seat.variable());
            costs.add(cents(penaltyPerStop.multiply(BigDecimal.valueOf(stops))));
        }
        model.minimize(LinearExpr.weightedSum(costVariables.toArray(new BoolVar[0]),
                costs.stream().mapToLong(Long::longValue).toArray()));

        CpSolver solver = new CpSolver();
        solver.getParameters().setMaxTimeInSeconds(timeLimit.toMillis() / 1000.0).setNumWorkers(
                Runtime.getRuntime().availableProcessors());
        CpSolverStatus status = solver.solve(model);
        if (status != CpSolverStatus.OPTIMAL && status != CpSolverStatus.FEASIBLE) {
            throw new IllegalStateException("No feasible trip plan found: " + status);
        }

        Set<Trip> trips = new HashSet<>();
        for (List<Option> options : List.of(there, back)) {
            for (Option option : options) {
                if (!solver.booleanValue(option.variable())) continue;
                Set<Person> passengers = seats.stream()
                        .filter(s -> s.option() == option && solver.booleanValue(s.variable()))
                        .map(Seat::person)
                        .collect(Collectors.toSet());
                Trip t = option.trip();
                trips.add(new Trip(t.date(), t.from(), t.vias(), t.to(), t.car(), passengers));
            }
        }
        if (sameDriverPostprocessing) {
            trips = SameDriverPostprocessing.apply(trips, event);
        }
        // every rental has exactly one trip there; the solver charged one cent per seat of the car on top of its price
        long tieBreak = trips.stream()
                .filter(t -> t.car() instanceof StadtmobilCar && t.to().equals(event.location()))
                .mapToLong(t -> t.car().seats() * TIE_BREAK_CENTS_PER_SEAT)
                .sum()
                // and every trip of a private car with a lower priority than the first
                + trips.stream().mapToLong(t -> priorityTieBreak(t.car())).sum();
        long price = Math.round(solver.objectiveValue()) - tieBreak;
        return new Plan(trips,
                status == CpSolverStatus.OPTIMAL ? Status.OPTIMAL : Status.FEASIBLE,
                BigDecimal.valueOf(price, 2),
                BigDecimal.valueOf(status == CpSolverStatus.OPTIMAL
                        ? price : (long) Math.floor(solver.bestObjectiveBound()) - tieBreak, 2));
    }

    private static long cents(BigDecimal euro) {
        return euro.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /**
     * Stadtmobil rentals. A rental is a (car, day there, day back) triple; every use of a car there is matched to
     * exactly one use of it back, on the same or a later day. The rental price (base fee, time and the kilometers
     * of the direct route there and back) hangs on that one variable instead of on every combination of trips.
     * The trips only add the detour kilometers of their via stops.
     */
    private void addRentals(CpModel model, Event event, List<Option> there, List<Option> back, List<Seat> allSeats,
                            List<BoolVar> costVariables, List<Long> costs) {
        Map<Car, List<Option>> thereOf = there.stream().filter(o -> o.trip().car() instanceof StadtmobilCar)
                .collect(Collectors.groupingBy(o -> o.trip().car()));
        Map<Car, List<Option>> backOf = back.stream().filter(o -> o.trip().car() instanceof StadtmobilCar)
                .collect(Collectors.groupingBy(o -> o.trip().car()));
        Set<Car> cars = new HashSet<>(thereOf.keySet());
        cars.addAll(backOf.keySet());

        BigDecimal directThere = Location.SUEDWERK_KARLSRUHE.distanceTo(event.location());
        BigDecimal directBack = event.location().distanceTo(Location.SUEDWERK_KARLSRUHE);
        BigDecimal directBoth = directThere.add(directBack);
        long directSeconds = Location.SUEDWERK_KARLSRUHE.durationTo(List.of(), event.location()).longValue();

        for (Car car : cars) {
            StadtmobilCar sm = (StadtmobilCar) car;
            Map<LocalDate, List<Option>> thereByDate = thereOf.getOrDefault(car, List.of()).stream()
                    .collect(Collectors.groupingBy(o -> o.trip().date()));
            Map<LocalDate, List<Option>> backByDate = backOf.getOrDefault(car, List.of()).stream()
                    .collect(Collectors.groupingBy(o -> o.trip().date()));

            Map<LocalDate, LinearExprBuilder> thereMatched = new java.util.HashMap<>();
            Map<LocalDate, LinearExprBuilder> backMatched = new java.util.HashMap<>();
            Map<LocalDate, List<BoolVar>> thereOvernight = new java.util.HashMap<>();
            Map<LocalDate, List<BoolVar>> backOvernight = new java.util.HashMap<>();
            Duration charge = chargingStop.multipliedBy(sm.chargingStops(directThere));
            for (LocalDate d1 : thereByDate.keySet()) {
                for (LocalDate d2 : backByDate.keySet()) {
                    if (d2.isBefore(d1)) continue;
                    BoolVar rental = model.newBoolVar("rental: %s %s-%s".formatted(sm.plate(), d1, d2));
                    thereMatched.computeIfAbsent(d1, d -> LinearExpr.newBuilder()).add(rental);
                    backMatched.computeIfAbsent(d2, d -> LinearExpr.newBuilder()).add(rental);
                    if (d2.isAfter(d1)) {
                        thereOvernight.computeIfAbsent(d1, d -> new ArrayList<>()).add(rental);
                        backOvernight.computeIfAbsent(d2, d -> new ArrayList<>()).add(rental);
                    }
                    costVariables.add(rental);
                    var start = event.earliestStartAt(d1).minusSeconds(directSeconds).minus(charge);
                    var end = event.latestEndAt(d2).plusSeconds(directSeconds).plus(charge);
                    BigDecimal total = sm.costs(Location.SUEDWERK_KARLSRUHE, start, List.of(event.location()),
                            Location.SUEDWERK_KARLSRUHE, end);
                    // one cent per seat: between cars of the same price the smaller one is preferred
                    costs.add(cents(total) + (long) sm.seats() * TIE_BREAK_CENTS_PER_SEAT);
                }
            }
            thereByDate.forEach((date, options) -> {
                LinearExprBuilder used = LinearExpr.newBuilder();
                options.forEach(o -> used.add(o.variable()));
                LinearExprBuilder matched = thereMatched.getOrDefault(date, LinearExpr.newBuilder());
                model.addEquality(matched, used);
            });
            backByDate.forEach((date, options) -> {
                LinearExprBuilder used = LinearExpr.newBuilder();
                options.forEach(o -> used.add(o.variable()));
                LinearExprBuilder matched = backMatched.getOrDefault(date, LinearExpr.newBuilder());
                model.addEquality(matched, used);
            });

            // a larger car that stays overnight is packed with luggage: one seat less
            if (overnightSeatLoss && usableSeats.applyAsInt(sm) > 6) {
                for (boolean isThere : new boolean[]{true, false}) {
                    for (Option option : (isThere ? thereOf : backOf).getOrDefault(car, List.of())) {
                        List<BoolVar> overnight = (isThere ? thereOvernight : backOvernight)
                                .getOrDefault(option.trip().date(), List.of());
                        if (overnight.isEmpty()) continue;
                        BoolVar loss = model.newBoolVar("overnight loss");
                        // loss = option chosen AND one of its rentals spans a night
                        LinearExprBuilder spans = LinearExpr.newBuilder();
                        overnight.forEach(spans::add);
                        model.addLessOrEqual(loss, option.variable());
                        model.addLessOrEqual(loss, spans);
                        LinearExprBuilder lower = LinearExpr.newBuilder();
                        lower.addTerm(loss, 1).addTerm(option.variable(), -1);
                        overnight.forEach(r -> lower.addTerm(r, -1));
                        model.addGreaterOrEqual(lower, -1);
                        LinearExprBuilder persons = LinearExpr.newBuilder();
                        allSeats.stream().filter(x -> x.option() == option).forEach(x -> persons.add(x.variable()));
                        persons.add(loss);
                        model.addLessOrEqual(persons, usableSeats.applyAsInt(sm));
                    }
                }
            }

            // detour kilometers of the via stops, at the price of the kilometers beyond the first 100
            BigDecimal twice = directBoth;
            BigDecimal perKm = sm.type().distanceCosts(twice.add(BigDecimal.ONE).toBigInteger(), sm.electric())
                    .subtract(sm.type().distanceCosts(twice.toBigInteger(), sm.electric()));
            for (boolean isThere : new boolean[]{true, false}) {
                BigDecimal direct = isThere ? directThere : directBack;
                for (Option option : (isThere ? thereOf : backOf).getOrDefault(car, List.of())) {
                    long detour = cents(legDistance(option.trip()).subtract(direct).multiply(perKm));
                    if (detour != 0) {
                        costVariables.add(option.variable());
                        costs.add(detour);
                    }
                }
            }
        }

        // identical cars are interchangeable: the first one is used at least as often as the next one
        Map<List<Object>, List<StadtmobilCar>> identical = cars.stream().map(c -> (StadtmobilCar) c)
                .collect(Collectors.groupingBy(c -> List.of(c.type(), c.seats(), c.electric(), c.rangeKm(), c.requirement())));
        for (List<StadtmobilCar> group : identical.values()) {
            group.sort(java.util.Comparator.comparing(StadtmobilCar::plate));
            for (int i = 0; i + 1 < group.size(); i++) {
                LinearExprBuilder difference = LinearExpr.newBuilder();
                for (Option o : concat(there, back)) {
                    if (o.trip().car().equals(group.get(i))) difference.add(o.variable());
                    else if (o.trip().car().equals(group.get(i + 1))) difference.addTerm(o.variable(), -1);
                }
                model.addGreaterOrEqual(difference, 0);
            }
        }
    }

    private static List<Option> concat(List<Option> a, List<Option> b) {
        List<Option> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    /**
     * One boolean per (trip, via order), at most one via option per trip, one trip per Stadtmobil car and day, and
     * one trip per driver and day. Electric cars only get options not longer than the configured distance.
     */
    private List<Option> addOptions(CpModel model, String label, Set<Trip> baseTrips,
                                    Function<LocalDate, Set<Location>> requiredVias) {
        List<Option> options = new ArrayList<>();
        for (Trip trip : baseTrips) {
            List<Literal> ofTrip = new ArrayList<>();
            for (List<Location> vias : permutationsOfAllSubsets(requiredVias.apply(trip.date()))) {
                Trip candidate = trip.withVias(vias);
                if (!isLegAllowed(candidate)) continue;
                BoolVar variable = model.newBoolVar("trip-%s: %s %s".formatted(label, trip, vias));
                options.add(new Option(candidate, variable));
                ofTrip.add(variable);
            }
            model.addAtMostOne(ofTrip);
        }

        options.stream()
                .filter(o -> o.trip().car() instanceof StadtmobilCar)
                .collect(Collectors.groupingBy(o -> List.of(o.trip().car(), o.trip().date())))
                .values()
                .forEach(group -> model.addAtMostOne(group.stream().<Literal>map(Option::variable).toList()));

        options.stream()
                .collect(Collectors.groupingBy(o -> List.of(o.trip().car().driver(), o.trip().date())))
                .values()
                .forEach(group -> model.addAtMostOne(group.stream().<Literal>map(Option::variable).toList()));
        return options;
    }

    private static long priorityTieBreak(Car car) {
        return car instanceof PrivateCar privateCar
                ? Math.max(0, privateCar.priority() - 1) * TIE_BREAK_CENTS_PER_PRIORITY_STEP : 0;
    }

    private boolean isLegAllowed(Trip trip) {
        if (trip.car() instanceof PrivateCar privateCar) return privateCar.canDrive(legDistance(trip));
        if (!(trip.car() instanceof StadtmobilCar car) || !car.electric()) return true;
        return legDistance(trip).compareTo(maxElectricLegKm) <= 0;
    }

    /** At most ceil(people / seats of the largest car) Stadtmobil trips per day. */
    private static void addStadtmobilCap(CpModel model, List<Option> options, int largestCarSeats,
                                         Function<LocalDate, Set<Person>> peopleAt) {
        options.stream()
                .filter(o -> o.trip().car() instanceof StadtmobilCar)
                .collect(Collectors.groupingBy(o -> o.trip().date()))
                .forEach((date, group) -> {
                    int cap = (peopleAt.apply(date).size() + largestCarSeats - 1) / largestCarSeats;
                    LinearExprBuilder sum = LinearExpr.newBuilder();
                    group.forEach(o -> sum.add(o.variable()));
                    model.addLessOrEqual(sum, cap);
                });
    }

    /**
     * Every travelling person sits in exactly one trip; a trip is only used if its driver sits in it, and carries at
     * most as many persons as the car has seats (nobody in an unused trip).
     */
    private void addPassengers(CpModel model, String label, List<Option> options, Set<LocalDate> dates,
                                      Function<LocalDate, Set<Person>> peopleAt,
                                      Map<Person, Participation> participationOf,
                                      BiPredicate<Participation, Trip> boards, List<Seat> allSeats) {
        List<Seat> seatsHere = new ArrayList<>();
        for (LocalDate date : dates) {
            List<Option> ofDate = options.stream().filter(o -> o.trip().date().equals(date)).toList();
            for (Person person : peopleAt.apply(date)) {
                Participation participation = participationOf.get(person);
                List<Literal> choices = new ArrayList<>();
                for (Option option : ofDate) {
                    if (!boards.test(participation, option.trip())) continue;
                    BoolVar variable = model.newBoolVar("person-on-%s: %s - %s".formatted(label, person, option.trip()));
                    seatsHere.add(new Seat(person, option, variable));
                    choices.add(variable);
                }
                if (choices.isEmpty()) {
                    throw new IllegalStateException(("No %s trip available for %s on %s (note: Stadtmobil drivers must be "
                            + "old / experienced enough for the car and comfortable with its size)").formatted(label, person, date));
                }
                model.addExactlyOne(choices);
            }
        }

        Map<Option, List<Seat>> byOption = seatsHere.stream().collect(Collectors.groupingBy(Seat::option));
        for (Option option : options) {
            List<Seat> seatsOfOption = byOption.getOrDefault(option, List.of());
            // nobody in an unused trip, and not more persons than seats
            LinearExprBuilder persons = LinearExpr.newBuilder();
            seatsOfOption.forEach(s -> persons.add(s.variable()));
            persons.addTerm(option.variable(), -usableSeats.applyAsInt(option.trip().car()));
            model.addLessOrEqual(persons, 0);
            // the driver must sit in his own trip
            Literal driverSeat = seatsOfOption.stream()
                    .filter(s -> s.person().equals(option.trip().car().driver()))
                    .map(Seat::variable).findFirst().orElse(null);
            if (driverSeat == null) {
                model.addEquality(option.variable(), 0);
            } else {
                model.addEquality(LinearExpr.newBuilder().add(option.variable()).addTerm(driverSeat, -1), 0);
            }
        }
        allSeats.addAll(seatsHere);
    }

    private static final Map<Trip, BigDecimal> LEG_DISTANCES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Distance of a leg including its vias; cached because every lookup may be a routing request. */
    public static BigDecimal legDistance(Trip trip) {
        return LEG_DISTANCES.computeIfAbsent(trip, CpSatTripPlanner::computeLegDistance);
    }

    private static BigDecimal computeLegDistance(Trip trip) {
        BigDecimal distance = BigDecimal.ZERO;
        Location last = trip.from();
        for (Location via : trip.vias()) {
            distance = distance.add(last.distanceTo(via));
            last = via;
        }
        return distance.add(last.distanceTo(trip.to()));
    }

    /** Charging stops an electric car needs on this leg because the leg is longer than its range. */
    public static int chargingStops(Trip trip) {
        if (!(trip.car() instanceof StadtmobilCar car) || !car.electric()) return 0;
        return car.chargingStops(legDistance(trip));
    }

    private static <T> List<List<T>> subsets(List<T> items) {
        List<List<T>> result = new ArrayList<>();
        int n = items.size();

        for (int mask = 0; mask < (1 << n); mask++) {
            List<T> subset = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) {
                    subset.add(items.get(i));
                }
            }
            result.add(subset);
        }
        return result;
    }

    private static <T> void permute(
            List<T> list,
            int start,
            List<List<T>> result
    ) {
        if (start == list.size()) {
            result.add(new ArrayList<>(list));
            return;
        }

        for (int i = start; i < list.size(); i++) {
            Collections.swap(list, start, i);
            permute(list, start + 1, result);
            Collections.swap(list, start, i);
        }
    }

    private static <T> List<List<T>> permutations(List<T> list) {
        List<List<T>> result = new ArrayList<>();
        permute(list, 0, result);
        return result;
    }

    public static <T> List<List<T>> permutationsOfAllSubsets(Set<T> set) {
        List<T> items = new ArrayList<>(set);
        List<List<T>> result = new ArrayList<>();

        for (List<T> subset : subsets(items)) {
            result.addAll(permutations(subset));
        }

        return result;
    }
}
