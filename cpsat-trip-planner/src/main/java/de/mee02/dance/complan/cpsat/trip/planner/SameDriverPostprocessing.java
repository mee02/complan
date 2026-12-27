package de.mee02.dance.complan.cpsat.trip.planner;

import de.mee02.dance.complan.model.Car;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Trip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * If possible, the person who drove a Stadtmobil car there also drives it back. This does not change the price: nobody
 * changes the trip, only who sits where. For a rental whose drivers differ, it first tries to put the driver there
 * behind the wheel on the way back, and if that is not possible the driver on the way back behind the wheel on the way
 * there. The new driver has to travel in the same direction on that day (in whatever car), be allowed to drive the car
 * then, and the swap must not break a stop (everybody still gets on and off where they want to).
 */
public final class SameDriverPostprocessing {
    private SameDriverPostprocessing() {
    }

    /** @param unresolved one line per rental whose drivers could not be made the same, with the reasons */
    record Result(Set<Trip> trips, List<String> unresolved) {
    }

    public static Set<Trip> apply(Set<Trip> planned, Event event) {
        return applyAndReport(planned, event).trips();
    }

    /** Like {@link #apply}, but also reports what could not be resolved; for the tests only. */
    static Result applyAndReport(Set<Trip> planned, Event event) {
        State state = new State(new ArrayList<>(planned), event);

        for (int pass = 0; pass <= state.rentals.size(); pass++) {
            boolean changed = false;
            for (int[] rental : state.rentals) {
                int there = rental[0], back = rental[1];
                if (state.matched(back)) continue;
                Person thereDriver = state.trips.get(there).car().driver();
                Person backDriver = state.trips.get(back).car().driver();
                if (state.reassign(back, thereDriver, false) == null || state.reassign(there, backDriver, false) == null) {
                    changed = true;
                }
            }
            if (!changed) break;
        }

        List<String> unresolved = new ArrayList<>();
        for (int[] rental : state.rentals) {
            int there = rental[0], back = rental[1];
            if (state.matched(back)) continue;
            Person thereDriver = state.trips.get(there).car().driver();
            Person backDriver = state.trips.get(back).car().driver();
            unresolved.add("%s: %s drives there, %s back. %s %s; %s %s".formatted(
                    state.plate(back), thereDriver.name(), backDriver.name(),
                    thereDriver.name(), state.reassign(back, thereDriver, true),
                    backDriver.name(), state.reassign(there, backDriver, true)));
        }
        return new Result(new HashSet<>(state.trips), unresolved);
    }

    private static final class State {
        final List<Trip> trips;
        final Event event;
        final Map<Person, Participation> participation;
        /** One rental per use of a Stadtmobil car: {index of its trip there, index of its trip back}. */
        final List<int[]> rentals = new ArrayList<>();
        final Map<Integer, Integer> partnerOf = new HashMap<>();

        State(List<Trip> trips, Event event) {
            this.trips = trips;
            this.event = event;
            this.participation = event.participations().stream()
                    .collect(Collectors.toMap(Participation::person, p -> p));

            Map<Car, List<Integer>> there = new HashMap<>();
            Map<Car, List<Integer>> back = new HashMap<>();
            for (int i = 0; i < trips.size(); i++) {
                Trip t = trips.get(i);
                if (!(t.car() instanceof StadtmobilCar)) continue;
                (isThere(t) ? there : back).computeIfAbsent(t.car(), c -> new ArrayList<>()).add(i);
            }
            Comparator<Integer> byDate = Comparator.comparing(i -> trips.get(i).date());
            there.forEach((car, thereIndices) -> {
                List<Integer> sortedThere = thereIndices.stream().sorted(byDate).toList();
                List<Integer> sortedBack = back.getOrDefault(car, List.of()).stream().sorted(byDate).toList();
                for (int k = 0; k < Math.min(sortedThere.size(), sortedBack.size()); k++) {
                    rentals.add(new int[]{sortedThere.get(k), sortedBack.get(k)});
                    partnerOf.put(sortedThere.get(k), sortedBack.get(k));
                    partnerOf.put(sortedBack.get(k), sortedThere.get(k));
                }
            });
            // the order decides which of several equally good swaps is made: keep it independent of the hash order
            rentals.sort(Comparator.<int[], java.time.LocalDate>comparing(r -> trips.get(r[0]).date())
                    .thenComparing(r -> plate(r[0])));
        }

        boolean isThere(Trip trip) {
            return trip.to().equals(event.location());
        }

        String plate(int index) {
            return trips.get(index).car() instanceof StadtmobilCar sm ? sm.plate() : "private car";
        }

        /** Whether the trip is part of a rental and has the same driver as the other trip of that rental. */
        boolean matched(int index) {
            Integer partner = partnerOf.get(index);
            return partner != null && trips.get(partner).car().driver().equals(trips.get(index).car().driver());
        }

        /** Whether the person gets on (there) or off (back) at a stop of this trip. */
        boolean stopFits(Trip trip, Person person, boolean there) {
            Participation p = participation.get(person);
            return there
                    ? trip.from().equals(p.comingFrom()) || trip.vias().contains(p.comingFrom())
                    : trip.to().equals(p.goingTo()) || trip.vias().contains(p.goingTo());
        }

        /**
         * Puts the person behind the wheel of the trip's car. The person swaps places with the current driver (who
         * becomes a passenger of the car the person came from). Returns null if done (or, in a dry run, possible),
         * otherwise the reason why not.
         */
        String reassign(int targetIndex, Person driver, boolean dryRun) {
            Trip target = trips.get(targetIndex);
            Person current = target.car().driver();
            if (current.equals(driver)) return null;
            boolean there = isThere(target);

            int sourceIndex = -1;
            for (int i = 0; i < trips.size(); i++) {
                Trip t = trips.get(i);
                if (t.date().equals(target.date()) && isThere(t) == there && t.passengers().contains(driver)) {
                    sourceIndex = i;
                }
            }
            if (sourceIndex < 0) {
                return "does not travel " + (there ? "there" : "back") + " with the team that day";
            }
            if (!(target.car() instanceof StadtmobilCar car) || !car.mayBeDrivenBy(driver, target.date())) {
                return "is not allowed to drive the car that day";
            }

            if (sourceIndex == targetIndex) {
                if (!dryRun) trips.set(targetIndex, withDriver(target, driver, target.passengers()));
                return null;
            }

            Trip source = trips.get(sourceIndex);
            boolean drivesSource = source.car().driver().equals(driver);
            if (drivesSource) {
                if (!(source.car() instanceof StadtmobilCar sourceCar)) return "drives their own private car";
                if (matched(sourceIndex)) return "already drives another rental both ways";
                if (!sourceCar.mayBeDrivenBy(current, source.date())) {
                    return "the current driver may not take over the other car";
                }
            }
            if (!stopFits(target, driver, there) || !stopFits(source, current, there)) {
                return "a stop would be missed";
            }

            if (!dryRun) {
                Set<Person> targetPassengers = new HashSet<>(target.passengers());
                targetPassengers.remove(current);
                targetPassengers.add(driver);
                Set<Person> sourcePassengers = new HashSet<>(source.passengers());
                sourcePassengers.remove(driver);
                sourcePassengers.add(current);
                trips.set(targetIndex, withDriver(target, driver, targetPassengers));
                trips.set(sourceIndex, drivesSource
                        ? withDriver(source, current, sourcePassengers) : withPassengers(source, sourcePassengers));
            }
            return null;
        }

        private static Trip withDriver(Trip trip, Person driver, Set<Person> passengers) {
            return new Trip(trip.date(), trip.from(), trip.vias(), trip.to(),
                    ((StadtmobilCar) trip.car()).drivenBy(driver), passengers);
        }

        private static Trip withPassengers(Trip trip, Set<Person> passengers) {
            return new Trip(trip.date(), trip.from(), trip.vias(), trip.to(), trip.car(), passengers);
        }
    }
}
