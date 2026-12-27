package de.mee02.dance.complan.registration.api;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

/** The complete personal data a person may change; what is missing is removed. */
public record ProfileUpdate(
        String firstName,
        String lastName,
        LocalDate birthDate,
        Optional<LocalDate> licenseSince,
        String comfortClass,
        int comfortSeats,
        Optional<Place> home,
        Set<DietId> diets
) {
}
