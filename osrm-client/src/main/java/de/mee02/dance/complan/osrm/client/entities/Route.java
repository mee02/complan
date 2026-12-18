package de.mee02.dance.complan.osrm.client.entities;

import java.math.BigDecimal;

public record Route(
        BigDecimal duration,
        BigDecimal distance
) {
}
