package de.mee02.dance.complan.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

public record PrivateCar(
        Person owner,
        int seats,
        BigDecimal costsPerKilometer,
        Optional<Integer> electricRangeKm,
        int priority
) implements Car {
    /** A combustion car with the default price per kilometer and the highest priority. */
    public PrivateCar(Person owner, int seats) {
        this(owner, seats, BigDecimal.valueOf(25, 2));
    }

    public PrivateCar(Person owner, int seats, BigDecimal costsPerKilometer) {
        this(owner, seats, costsPerKilometer, Optional.empty(), 1);
    }

    /** An electric car that can drive {@code rangeKm} on a single leg. */
    public static PrivateCar electric(Person owner, int seats, int rangeKm) {
        return new PrivateCar(owner, seats, BigDecimal.valueOf(25, 2), Optional.of(rangeKm), 1);
    }

    /** The same car with another priority; of the cars of one owner, the one with the lower number is preferred. */
    public PrivateCar withPriority(int priority) {
        return new PrivateCar(owner, seats, costsPerKilometer, electricRangeKm, priority);
    }

    public boolean electric() {
        return electricRangeKm.isPresent();
    }

    /** Whether the car can drive a single leg of this length; electric cars do not charge on the way. */
    public boolean canDrive(BigDecimal legKm) {
        return electricRangeKm.map(range -> legKm.compareTo(BigDecimal.valueOf(range)) <= 0).orElse(true);
    }

    @Override
    public Person driver() {
        return owner;
    }

    @Override
    public BigDecimal costs(Location from, LocalDateTime startTime,
                            List<Location> vias,
                            Location to, LocalDateTime endTime) {
        BigDecimal dist = BigDecimal.ZERO;
        Location last = from;

        for (Location via : vias) {
            dist = dist.add(last.distanceTo(via));
            last = via;
        }

        return dist.add(last.distanceTo(to)).multiply(costsPerKilometer);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        PrivateCar that = (PrivateCar) o;
        return seats == that.seats && priority == that.priority && Objects.equals(owner, that.owner)
                && Objects.equals(costsPerKilometer, that.costsPerKilometer)
                && Objects.equals(electricRangeKm, that.electricRangeKm);
    }

    @Override
    public int hashCode() {
        return Objects.hash(owner, seats, costsPerKilometer, electricRangeKm, priority);
    }
}
