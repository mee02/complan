package de.mee02.dance.complan.model;

import java.time.LocalDate;

public record HotelStay(
        Person person,
        Location location,
        LocalDate start,
        LocalDate end
) {
}
