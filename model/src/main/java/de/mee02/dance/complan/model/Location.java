package de.mee02.dance.complan.model;

import de.mee02.dance.complan.common.DistanceCalculator;

import java.math.BigDecimal;
import java.util.List;
import java.util.ServiceLoader;

public record Location(
        String name,
        BigDecimal latitude,
        BigDecimal longitude
) {
    public static final Location SUEDWERK_KARLSRUHE = new Location("Südwerk Karlsruhe",
            BigDecimal.valueOf(49002794852983534L, 15),
            BigDecimal.valueOf(8413984115809079L, 15)
    );

    private static final DistanceCalculator DISTANCE_CALCULATOR = ServiceLoader.load(DistanceCalculator.class)
            .findFirst()
            .orElseGet(() -> {
                // TODO LOG MISSING CALCULATOR
                return new DistanceCalculator() {
                    @Override
                    public BigDecimal minDistance(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
                        return BigDecimal.valueOf(-1);
                    }

                    @Override
                    public BigDecimal minDuration(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
                        return BigDecimal.valueOf(-1);
                    }
                };
            });

    public BigDecimal distanceTo(Location destination) {
        return DISTANCE_CALCULATOR.minDistance(this.latitude, this.longitude,
                destination.latitude, destination.longitude);
    }

    public BigDecimal durationTo(List<Location> vias, Location destination) {
        BigDecimal duration = BigDecimal.ZERO;
        Location last = this;

        for (Location via : vias) {
            duration = duration.add(DISTANCE_CALCULATOR.minDuration(last.latitude, last.longitude, via.latitude, via.longitude));
            last = via;
        }

        return duration.add(DISTANCE_CALCULATOR.minDuration(last.latitude, last.longitude, destination.latitude, destination.longitude));
    }

    @Override
    public String toString() {
        return name;
    }
}
