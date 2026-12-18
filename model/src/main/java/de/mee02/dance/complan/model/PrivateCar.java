package de.mee02.dance.complan.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public record PrivateCar(
        Person owner,
        int seats,
        BigDecimal costsPerKilometer
) implements Car {
    public PrivateCar(Person owner, int seats) {
        this(owner, seats, BigDecimal.valueOf(25, 2));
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
        return seats == that.seats && Objects.equals(owner, that.owner) && Objects.equals(costsPerKilometer, that.costsPerKilometer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(owner, seats, costsPerKilometer);
    }
}
