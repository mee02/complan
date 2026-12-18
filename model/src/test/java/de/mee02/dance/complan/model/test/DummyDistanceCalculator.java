package de.mee02.dance.complan.model.test;

import de.mee02.dance.complan.common.DistanceCalculator;

import java.math.BigDecimal;

public class DummyDistanceCalculator implements DistanceCalculator {
    @Override
    public BigDecimal minDistance(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal minDuration(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        return BigDecimal.ZERO;
    }
}
