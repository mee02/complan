package de.mee02.dance.complan.model.test;

import de.mee02.dance.complan.model.DriverRequirement;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.StadtmobilCar;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestDriverRequirement {
    private static final LocalDate DAY = LocalDate.of(2026, 1, 31);

    private static final StadtmobilCar.Type H = StadtmobilCar.Type.H;

    private static Person person(LocalDate birth, LocalDate licence) {
        return new Person("P", Set.of(), birth, licence, H, 9);
    }

    private static Person adult() {
        return person(LocalDate.of(1990, 1, 1), LocalDate.of(2010, 1, 1));
    }

    private static final StadtmobilCar TESLA = StadtmobilCar.electric(5, StadtmobilCar.Type.G, "tesla", 280)
            .requiring(DriverRequirement.FROM_25_PLUS_2);
    private static final StadtmobilCar ID3 = StadtmobilCar.electric(5, StadtmobilCar.Type.E, "id3", 250);
    private static final StadtmobilCar TRANSIT = new StadtmobilCar(9, StadtmobilCar.Type.G, "transit")
            .requiring(DriverRequirement.TWO_YEARS);
    private static final StadtmobilCar BORN = StadtmobilCar.electric(5, StadtmobilCar.Type.D, "born", 195);

    @Test
    void requirementsDifferPerModelNotPerClass() {
        assertEquals(DriverRequirement.STANDARD, ID3.driverRequirement());          // class E, no entry
        assertEquals(DriverRequirement.FROM_25_PLUS_2, TESLA.driverRequirement());
        assertEquals(DriverRequirement.TWO_YEARS, TRANSIT.driverRequirement());
        assertEquals(DriverRequirement.STANDARD, new StadtmobilCar(5, StadtmobilCar.Type.D).driverRequirement());
    }

    @Test
    void modelsWith25PlusTwoNeedAgeAndLicence() {
        StadtmobilCar tesla = TESLA;
        assertTrue(tesla.mayBeDrivenBy(person(LocalDate.of(2000, 1, 31), LocalDate.of(2018, 5, 1)), DAY));   // 26, 7 years
        assertFalse(tesla.mayBeDrivenBy(person(LocalDate.of(2001, 2, 1), LocalDate.of(2018, 5, 1)), DAY));   // 24
        assertFalse(tesla.mayBeDrivenBy(person(LocalDate.of(1990, 1, 1), LocalDate.of(2024, 2, 1)), DAY));   // licence < 2 years
        assertFalse(tesla.mayBeDrivenBy(person(LocalDate.of(1990, 1, 1), LocalDate.of(2027, 1, 1)), DAY));   // licence in the future
    }

    @Test
    void modelsWithoutEntryNeedOnlyAnAdult() {
        Person nineteen = person(LocalDate.of(2006, 6, 1), LocalDate.of(2025, 6, 1));
        assertTrue(ID3.mayBeDrivenBy(nineteen, DAY));              // class E, still allowed
        assertFalse(TRANSIT.mayBeDrivenBy(nineteen, DAY));      // 2 years needed
        assertTrue(TRANSIT.mayBeDrivenBy(person(LocalDate.of(2006, 6, 1), LocalDate.of(2023, 6, 1)), DAY));
        assertFalse(BORN.mayBeDrivenBy(person(LocalDate.of(2010, 1, 1), LocalDate.of(2026, 1, 1)), DAY)); // minor
    }

    @Test
    void chargingStopsFollowTheRange() {
        StadtmobilCar car = StadtmobilCar.electric(5, StadtmobilCar.Type.D, "x", 150);
        assertEquals(0, car.chargingStops(new BigDecimal("150")));
        assertEquals(1, car.chargingStops(new BigDecimal("161.2")));
        assertEquals(1, car.chargingStops(new BigDecimal("300")));
        assertEquals(2, car.chargingStops(new BigDecimal("301")));
        assertEquals(0, new StadtmobilCar(5, StadtmobilCar.Type.D).chargingStops(new BigDecimal("900")));
    }

    @Test
    void comfortLimitIsAHardLimitPerClassAndSeats() {
        Person p = adult().withComfortLimit(StadtmobilCar.Type.D, 5);
        assertTrue(new StadtmobilCar(5, StadtmobilCar.Type.D).mayBeDrivenBy(p, DAY));
        assertFalse(new StadtmobilCar(5, StadtmobilCar.Type.E).mayBeDrivenBy(p, DAY));
        assertFalse(new StadtmobilCar(9, StadtmobilCar.Type.D).mayBeDrivenBy(p, DAY));
        assertTrue(new StadtmobilCar(9, StadtmobilCar.Type.G).mayBeDrivenBy(adult(), DAY));
        assertEquals(adult(), p); // comfort is not part of the identity
    }

    @Test
    void peopleAreComfortableWithTheSizeOfTheirOwnCars() {
        Person plain = new Person("P", Set.of(), adult().birthDate(), adult().licenseSince().orElseThrow(), StadtmobilCar.Type.D, 4);
        Person owner = new Person("P", Set.of(new de.mee02.dance.complan.model.PrivateCar(plain, 7)),
                adult().birthDate(), adult().licenseSince().orElseThrow(), StadtmobilCar.Type.D, 4);
        assertTrue(new StadtmobilCar(7, StadtmobilCar.Type.D).mayBeDrivenBy(owner, DAY));    // own car has 7 seats
        assertFalse(new StadtmobilCar(8, StadtmobilCar.Type.D).mayBeDrivenBy(owner, DAY));
        assertFalse(new StadtmobilCar(5, StadtmobilCar.Type.E).mayBeDrivenBy(owner, DAY));   // class limit stays
    }

    @Test
    void comfortSeatsMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> adult().withComfortLimit(H, 0));
    }

    @Test
    void homeIsOptional() {
        Person nowhere = adult();
        var home = new de.mee02.dance.complan.model.Location("Home", java.math.BigDecimal.valueOf(49), java.math.BigDecimal.valueOf(8));

        assertTrue(nowhere.home().isEmpty());
        assertEquals(java.util.Optional.of(home), nowhere.withHome(home).home());
        assertTrue(nowhere.withHome(home).withComfortLimit(StadtmobilCar.Type.D, 4).home().isPresent());
        assertEquals(nowhere, nowhere.withHome(home));
    }

    @Test
    void withoutLicenceNobodyMayDrive() {
        Person noLicence = new Person("P", Set.of(), adult().birthDate(), java.util.Optional.empty(),
                StadtmobilCar.Type.H, 9, java.util.Optional.empty(), "", "");
        assertFalse(noLicence.hasLicenseOn(DAY));
        assertEquals(0, noLicence.licenseYearsOn(DAY));
        assertFalse(DriverRequirement.STANDARD.isMetBy(noLicence, DAY));
        assertFalse(new StadtmobilCar(5, StadtmobilCar.Type.C).mayBeDrivenBy(noLicence, DAY));
    }

    @Test
    void fullNameIsNotPartOfTheIdentity() {
        Person named = adult().withFullName("Erika", "Mustermann");
        assertEquals(adult(), named);
        assertEquals("Erika", named.firstName());
        assertFalse(named.toString().contains("Mustermann"));
    }
}
