package de.mee02.dance.complan.registration.api;

import java.math.BigDecimal;
import java.util.Optional;

/** The data of a car to create ({@code id} empty) or to change. */
public record CarUpdate(
        Optional<CarId> id,
        PersonId owner,
        int seats,
        Drive drive,
        String make,
        int priority,
        Optional<Integer> electricRangeKm,
        BigDecimal costPerKm
) {
}
