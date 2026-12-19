package de.mee02.dance.complan.model;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record Person(
        String name,
        Set<PrivateCar> ownedCars,
        LocalDate birthDate,
        LocalDate licenseSince,
        StadtmobilCar.Type maxComfortableType,
        int maxComfortableSeats,
        Optional<Location> home
) {
    public Person {
        if (maxComfortableSeats < 1) throw new IllegalArgumentException("maxComfortableSeats must be positive");
    }

    /** A person without a known home location; features that need one ignore them. */
    public Person(String name, Set<PrivateCar> ownedCars, LocalDate birthDate, LocalDate licenseSince,
                  StadtmobilCar.Type maxComfortableType, int maxComfortableSeats) {
        this(name, ownedCars, birthDate, licenseSince, maxComfortableType, maxComfortableSeats, Optional.empty());
    }

    /** The same person living at the given location. */
    public Person withHome(Location home) {
        return new Person(name, ownedCars, birthDate, licenseSince, maxComfortableType, maxComfortableSeats,
                Optional.of(home));
    }

    /** The same person with another comfort limit (the largest class and number of seats they feel comfortable with). */
    public Person withComfortLimit(StadtmobilCar.Type maxType, int maxSeats) {
        return new Person(name, ownedCars, birthDate, licenseSince, maxType, maxSeats, home);
    }

    /**
     * Whether the person feels comfortable driving a (Stadtmobil) car of this class and size; a hard limit. People
     * are always comfortable with the size of their own cars, so the number of seats is never limited below that.
     */
    public boolean isComfortableWith(StadtmobilCar.Type type, int seats) {
        int ownSeats = ownedCars.stream().mapToInt(PrivateCar::seats).max().orElse(0);
        return type.ordinal() <= maxComfortableType.ordinal() && seats <= Math.max(maxComfortableSeats, ownSeats);
    }

    /** Age in full years on the given day. */
    public int ageOn(LocalDate date) {
        return Period.between(birthDate, date).getYears();
    }

    /** Full years the (EU) driving licence has been held on the given day. */
    public int licenseYearsOn(LocalDate date) {
        return Period.between(licenseSince, date).getYears();
    }

    @Override
    public String toString() {
        return "Person[" +
                "name='" + name + '\'' +
                ']';
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Person person = (Person) o;
        return Objects.equals(name, person.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}
