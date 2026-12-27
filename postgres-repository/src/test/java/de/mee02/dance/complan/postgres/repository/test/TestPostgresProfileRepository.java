package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.postgres.repository.PostgresProfileRepository;
import de.mee02.dance.complan.registration.api.CarData;
import de.mee02.dance.complan.registration.api.CarId;
import de.mee02.dance.complan.registration.api.CarUpdate;
import de.mee02.dance.complan.registration.api.ConflictException;
import de.mee02.dance.complan.registration.api.DietId;
import de.mee02.dance.complan.registration.api.Drive;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.Profile;
import de.mee02.dance.complan.registration.api.ProfileUpdate;
import de.mee02.dance.complan.registration.api.ValidationException;
import de.mee02.dance.complan.registration.api.Versioned;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ids are those of seed.sql: 1 P01 and 2 P02 (team A), 3 P3 (coach of A, scoped role coach), 4 ORG, 5 ADM, 6 P06 (team B). */
public class TestPostgresProfileRepository {
    private static final PersonId P01 = new PersonId(1), P02 = new PersonId(2), P3 = new PersonId(3), ORG = new PersonId(4),
            ADM = new PersonId(5), P06 = new PersonId(6);

    private PostgresProfileRepository repository;

    @BeforeEach
    void database() throws Exception {
        repository = new PostgresProfileRepository(TestDatabase.seeded());
    }

    private static ProfileUpdate update(Profile p) {
        return new ProfileUpdate(p.firstName(), p.lastName(), p.birthDate().get(),
                Optional.ofNullable(p.license().get().since()), p.license().get().comfortClass(), p.license().get().comfortSeats(),
                Optional.ofNullable(p.home().get()), Set.copyOf(p.diets().get().stream().map(d -> d.id()).toList()));
    }

    @Test
    void aPersonSeesEverythingOfThemselves() {
        Versioned<Profile> own = repository.profile(P01, P01);
        Profile p = own.value();
        assertEquals("P01", p.shortName());
        assertEquals(LocalDate.of(2000, 1, 1), p.birthDate().get());
        assertEquals("G", p.license().get().comfortClass());
        assertEquals("Teststrasse 1, Karlsruhe", p.home().get().address());
        assertEquals(List.of("vegetarian"), p.diets().get().stream().map(d -> d.description()).toList());
        assertEquals(0, own.version());
    }

    @Test
    void withoutARoleOthersAreNotVisibleAtAll() {
        assertThrows(ForbiddenException.class, () -> repository.profile(P02, P01));
        // nobody learns from the error whether a person exists; those who may look get NotFound
        assertThrows(ForbiddenException.class, () -> repository.profile(P01, new PersonId(999)));
        assertThrows(NotFoundException.class, () -> repository.profile(ADM, new PersonId(999)));
    }

    @Test
    void aTeamScopedRoleShowsOnlyWhatItAllowsAndOnlyForThatTeam() {
        // P3 has the role coach for team A: basic data and diets, no birth date, licence or home
        Profile p = repository.profile(P3, P01).value();
        assertEquals("Erika", p.firstName());
        assertTrue(p.diets().visible());
        assertFalse(p.birthDate().visible());
        assertFalse(p.license().visible());
        assertFalse(p.home().visible());
        assertThrows(IllegalStateException.class, () -> p.birthDate().get());
        assertThrows(ForbiddenException.class, () -> repository.profile(P3, P06));      // team B
    }

    @Test
    void rolesDecideWhatElseIsVisible() {
        Profile organizer = repository.profile(ORG, P01).value();                        // organizer: licence, no diet
        assertTrue(organizer.license().visible());
        assertFalse(organizer.diets().visible());
        Profile admin = repository.profile(ADM, P01).value();
        assertTrue(admin.birthDate().visible() && admin.home().visible() && admin.diets().visible() && admin.license().visible());
    }

    @Test
    void aPersonChangesTheirData() {
        Versioned<Profile> before = repository.profile(P01, P01);
        ProfileUpdate u = new ProfileUpdate("Erika", "Neuname", LocalDate.of(2000, 1, 2), Optional.empty(), "D", 7,
                Optional.of(new Place("Neue Strasse 2, Pforzheim", new BigDecimal("48.8912345"), new BigDecimal("8.6987654"))),
                Set.of(new DietId(1), new DietId(2)));
        Versioned<Profile> after = repository.updateProfile(P01, P01, u, before.version());
        assertEquals(1, after.version());
        Profile p = after.value();
        assertEquals("Neuname", p.lastName());
        assertNull(p.license().get().since());
        assertEquals("D", p.license().get().comfortClass());
        assertEquals(7, p.license().get().comfortSeats());
        assertEquals(new BigDecimal("48.89123"), p.home().get().latitude());       // stored with five decimals
        assertEquals(2, p.diets().get().size());
        assertEquals(p.lastName(), repository.profile(ADM, P01).value().lastName());

        Profile removed = repository.updateProfile(P01, P01, new ProfileUpdate("Erika", "Neuname", LocalDate.of(2000, 1, 2),
                Optional.empty(), "D", 7, Optional.empty(), Set.of()), 1).value();
        assertNull(removed.home().get());
        assertEquals(List.of(), removed.diets().get());
    }

    private static void assertNull(Object o) {
        org.junit.jupiter.api.Assertions.assertNull(o);
    }

    @Test
    void aStaleVersionIsAConflictAndNobodyElseCanChangeTheData() {
        Versioned<Profile> read = repository.profile(P01, P01);
        repository.updateProfile(P01, P01, update(read.value()), read.version());       // the first tab saves
        assertThrows(ConflictException.class, () -> repository.updateProfile(P01, P01, update(read.value()), read.version()));
        assertThrows(ForbiddenException.class, () -> repository.updateProfile(ADM, P01, update(read.value()), 1));
    }

    @Test
    void invalidInputIsReportedPerField() {
        Profile p = repository.profile(P01, P01).value();
        ProfileUpdate ok = update(p);
        var seats = new ProfileUpdate(ok.firstName(), ok.lastName(), ok.birthDate(), ok.licenseSince(), ok.comfortClass(), 0, ok.home(), ok.diets());
        assertEquals("comfortSeats", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, seats, 0)).field());
        var cls = new ProfileUpdate(ok.firstName(), ok.lastName(), ok.birthDate(), ok.licenseSince(), "Z", 5, ok.home(), ok.diets());
        assertEquals("comfortClass", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, cls, 0)).field());
        var name = new ProfileUpdate(" ", ok.lastName(), ok.birthDate(), ok.licenseSince(), ok.comfortClass(), 5, ok.home(), ok.diets());
        assertEquals("firstName", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, name, 0)).field());
        var licence = new ProfileUpdate(ok.firstName(), ok.lastName(), ok.birthDate(), Optional.of(LocalDate.of(1990, 1, 1)), ok.comfortClass(), 5, ok.home(), ok.diets());
        assertEquals("licenseSince", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, licence, 0)).field());
        var home = new ProfileUpdate(ok.firstName(), ok.lastName(), ok.birthDate(), ok.licenseSince(), ok.comfortClass(), 5,
                Optional.of(new Place("Nirgendwo", new BigDecimal("91"), BigDecimal.ONE)), ok.diets());
        assertEquals("home.latitude", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, home, 0)).field());
        var diet = new ProfileUpdate(ok.firstName(), ok.lastName(), ok.birthDate(), ok.licenseSince(), ok.comfortClass(), 5, ok.home(), Set.of(new DietId(99)));
        assertEquals("diets", assertThrows(ValidationException.class, () -> repository.updateProfile(P01, P01, diet, 0)).field());
        assertEquals(0, repository.profile(P01, P01).version());                          // nothing was saved
        assertEquals("vegetarian", repository.profile(P01, P01).value().diets().get().get(0).description());
    }

    @Test
    void carsAreGuardedByAPermission() {
        List<Versioned<CarData>> own = repository.cars(P3, P3);
        assertEquals(List.of(1, 2), own.stream().map(c -> c.value().priority()).toList());   // by priority
        assertEquals(Drive.COMBUSTION, own.get(0).value().drive());
        assertEquals(Optional.of(200), own.get(1).value().electricRangeKm());
        assertEquals(2, repository.cars(ORG, P3).size());                                     // organizer: PROFILE_READ_CARS
        assertEquals(2, repository.cars(ADM, P3).size());
        assertThrows(ForbiddenException.class, () -> repository.cars(P01, P3));              // no role
        assertThrows(ForbiddenException.class, () -> repository.cars(new PersonId(7), P3));  // role for another team only
    }

    @Test
    void anOwnerManagesTheirCars() {
        CarUpdate create = new CarUpdate(Optional.empty(), P01, 4, Drive.ELECTRIC, "Neu", 1, Optional.of(300), new BigDecimal("0.3"));
        Versioned<CarData> created = repository.saveCar(P01, create, null);
        assertEquals(0, created.version());
        assertEquals(new BigDecimal("0.30"), created.value().costPerKm());
        assertEquals(1, repository.cars(P01, P01).size());

        CarUpdate change = new CarUpdate(Optional.of(created.value().id()), P01, 5, Drive.COMBUSTION, "Neu", 1, Optional.empty(), new BigDecimal("0.25"));
        Versioned<CarData> changed = repository.saveCar(P01, change, 0);
        assertEquals(1, changed.version());
        assertEquals(Drive.COMBUSTION, repository.cars(P01, P01).get(0).value().drive());
        assertThrows(ConflictException.class, () -> repository.saveCar(P01, change, 0));       // stale

        assertThrows(ConflictException.class, () -> repository.deleteCar(P01, created.value().id(), 0));
        repository.deleteCar(P01, created.value().id(), 1);
        assertEquals(0, repository.cars(P01, P01).size());
        assertThrows(NotFoundException.class, () -> repository.deleteCar(P01, created.value().id(), 1));
    }

    @Test
    void onlyTheOwnerChangesCarsAndTheDataMustBeConsistent() {
        CarId foreign = repository.cars(P3, P3).get(0).value().id();
        CarUpdate takeOver = new CarUpdate(Optional.of(foreign), P01, 9, Drive.COMBUSTION, "Mine", 1, Optional.empty(), BigDecimal.ONE);
        assertThrows(ForbiddenException.class, () -> repository.saveCar(P01, takeOver, 0));
        assertThrows(ForbiddenException.class, () -> repository.saveCar(ADM, new CarUpdate(Optional.empty(), P3, 4, Drive.COMBUSTION, "x", 1, Optional.empty(), BigDecimal.ONE), null));
        assertThrows(ForbiddenException.class, () -> repository.deleteCar(P01, foreign, 0));

        CarUpdate noRange = new CarUpdate(Optional.empty(), P01, 4, Drive.ELECTRIC, "E", 1, Optional.empty(), BigDecimal.ONE);
        assertEquals("electricRangeKm", assertThrows(ValidationException.class, () -> repository.saveCar(P01, noRange, null)).field());
        CarUpdate rangeForCombustion = new CarUpdate(Optional.empty(), P01, 4, Drive.COMBUSTION, "V", 1, Optional.of(100), BigDecimal.ONE);
        assertEquals("electricRangeKm", assertThrows(ValidationException.class, () -> repository.saveCar(P01, rangeForCombustion, null)).field());
        CarUpdate noSeats = new CarUpdate(Optional.empty(), P01, 0, Drive.COMBUSTION, "V", 1, Optional.empty(), BigDecimal.ONE);
        assertEquals("seats", assertThrows(ValidationException.class, () -> repository.saveCar(P01, noSeats, null)).field());
        CarUpdate idWithoutVersion = new CarUpdate(Optional.of(foreign), P3, 4, Drive.COMBUSTION, "V", 1, Optional.empty(), BigDecimal.ONE);
        assertEquals("id", assertThrows(ValidationException.class, () -> repository.saveCar(P3, idWithoutVersion, null)).field());
    }

    @Test
    void theDietsToChooseFrom() {
        assertEquals(List.of("vegetarian", "vegan"), repository.diets().stream().map(d -> d.description()).toList());
    }
}
