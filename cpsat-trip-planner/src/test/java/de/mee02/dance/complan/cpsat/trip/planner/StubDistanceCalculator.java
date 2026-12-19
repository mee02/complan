package de.mee02.dance.complan.cpsat.trip.planner;

import de.mee02.dance.complan.common.DistanceCalculator;

import java.math.BigDecimal;

/** Every route is 100 km and takes an hour; provided to the model through the ServiceLoader in the tests. */
public class StubDistanceCalculator implements DistanceCalculator {
    @Override
    public BigDecimal minDistance(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        return BigDecimal.valueOf(100);
    }

    @Override
    public BigDecimal minDuration(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        return BigDecimal.valueOf(3600);
    }
}
