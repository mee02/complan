package de.mee02.dance.complan.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface Car {
    int seats();
    Person driver();

    /** What a driver must fulfil to drive this car. */
    default DriverRequirement driverRequirement() {
        return DriverRequirement.STANDARD;
    }

    /** Whether the person may drive this car on the given day. */
    default boolean mayBeDrivenBy(Person person, LocalDate date) {
        return driverRequirement().isMetBy(person, date);
    }

    BigDecimal costs(Location from, LocalDateTime startTime,
                     List<Location> vias,
                     Location to, LocalDateTime endTime);
}
