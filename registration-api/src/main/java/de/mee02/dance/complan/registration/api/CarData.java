package de.mee02.dance.complan.registration.api;

import java.math.BigDecimal;
import java.util.Optional;

/** A private car; {@code electricRangeKm} is present exactly for electric cars. */
public record CarData(
        CarId id,
        PersonId owner,
        int seats,
        Drive drive,
        String make,
        int priority,
        Optional<Integer> electricRangeKm,
        BigDecimal costPerKm
) {
}
