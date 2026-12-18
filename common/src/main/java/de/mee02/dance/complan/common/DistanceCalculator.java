package de.mee02.dance.complan.common;

import java.math.BigDecimal;

public interface DistanceCalculator {
    BigDecimal minDistance(BigDecimal lat1, BigDecimal lon1,
                           BigDecimal lat2, BigDecimal lon2);
    BigDecimal minDuration(BigDecimal lat1, BigDecimal lon1,
                           BigDecimal lat2, BigDecimal lon2);
}
