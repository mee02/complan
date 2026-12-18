package de.mee02.dance.complan.osrm.client.test;

import de.mee02.dance.complan.common.DistanceCalculator;
import de.mee02.dance.complan.osrm.client.OsrmClient;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

public class OsrmClientTest {
    @Test
    public void testDistance() {
        DistanceCalculator calculator = new OsrmClient();

        Assertions.assertTrue(calculator.minDistance(BigDecimal.valueOf(52517037, 6), BigDecimal.valueOf(13388860, 6),
                        BigDecimal.valueOf(52523219, 6), BigDecimal.valueOf(13428555, 6))
                .subtract(BigDecimal.valueOf(38, 1)).abs().compareTo(BigDecimal.valueOf(1, 1)) < 0);
    }
}
