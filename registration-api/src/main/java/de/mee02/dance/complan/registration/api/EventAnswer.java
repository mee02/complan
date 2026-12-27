package de.mee02.dance.complan.registration.api;

import java.util.Optional;

/** How a person takes part in an event. Empty places mean the default, Südwerk Karlsruhe. */
public record EventAnswer(
        boolean providesCar,
        boolean staysOvernight,
        boolean needsHotel,
        boolean travelsThereWithTeam,
        boolean travelsBackWithTeam,
        Optional<Place> comingFrom,
        Optional<Place> goingTo,
        Optional<String> comment
) {
}
