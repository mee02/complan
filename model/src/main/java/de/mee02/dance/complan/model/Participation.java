package de.mee02.dance.complan.model;

public record Participation(
        Person person,
        boolean providesCar,
        boolean staysOvernight,
        boolean needsHotelForOvernight,
        boolean travelsThereWithTeam,
        boolean travelsBackWithTeam,
        Location comingFrom,
        Location goingTo
) {
    public Participation(Person person,
                         boolean providesCar,
                         boolean staysOvernight,
                         boolean needsHotelForOvernight,
                         boolean travelsThereWithTeam,
                         boolean travelsBackWithTeam) {
        this(
                person,
                providesCar,
                staysOvernight,
                needsHotelForOvernight,
                travelsThereWithTeam,
                travelsBackWithTeam,
                Location.SUEDWERK_KARLSRUHE,
                Location.SUEDWERK_KARLSRUHE
        );
    }
}
