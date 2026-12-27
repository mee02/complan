package de.mee02.dance.complan.registration.api;

import java.time.LocalDate;
import java.util.List;

/** Everything but the names may be {@linkplain Restricted hidden}, depending on the permissions of the actor. */
public record Profile(
        PersonId id,
        String shortName,
        String firstName,
        String lastName,
        Restricted<LocalDate> birthDate,
        Restricted<LicenseData> license,
        Restricted<Place> home,
        Restricted<List<Diet>> diets
) {
    /** Driving licence (none: {@code since} is null) and the largest car class and size the person is comfortable with. */
    public record LicenseData(LocalDate since, String comfortClass, int comfortSeats) {
    }
}
