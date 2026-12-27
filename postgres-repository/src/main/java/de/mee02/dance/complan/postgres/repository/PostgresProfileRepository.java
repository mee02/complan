package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.CarData;
import de.mee02.dance.complan.registration.api.CarId;
import de.mee02.dance.complan.registration.api.CarUpdate;
import de.mee02.dance.complan.registration.api.ConflictException;
import de.mee02.dance.complan.registration.api.Diet;
import de.mee02.dance.complan.registration.api.DietId;
import de.mee02.dance.complan.registration.api.Drive;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.Permission;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.Profile;
import de.mee02.dance.complan.registration.api.ProfileRepository;
import de.mee02.dance.complan.registration.api.ProfileUpdate;
import de.mee02.dance.complan.registration.api.Restricted;
import de.mee02.dance.complan.registration.api.ValidationException;
import de.mee02.dance.complan.registration.api.Versioned;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link ProfileRepository} on the Postgres schema. Never logs data of people. */
public class PostgresProfileRepository implements ProfileRepository {
    private static final String CLASSES = "ABCDEFGH";

    private final DataSource dataSource;

    public PostgresProfileRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Diet> diets() {
        return Tx.read(dataSource, c -> {
            List<Diet> diets = new ArrayList<>();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, description FROM diet ORDER BY id")) {
                while (rs.next()) diets.add(new Diet(new DietId(rs.getLong(1)), rs.getString(2)));
            }
            return diets;
        });
    }

    @Override
    public Versioned<Profile> profile(PersonId actor, PersonId person) {
        return Tx.read(dataSource, c -> readProfile(c, Access.of(c, actor.value()), person.value()));
    }

    private static Versioned<Profile> readProfile(Connection c, Access access, long person) throws SQLException {
        if (!access.can(Permission.PROFILE_READ_BASIC, person)) {
            throw new ForbiddenException("No right to see this person");
        }
        try (PreparedStatement st = c.prepareStatement(
                "SELECT short_name, first_name, last_name, birth_date, license_since, comfort_class::text, comfort_seats, "
                        + "home_address, home_lat, home_lng, version FROM person WHERE id = ?")) {
            st.setLong(1, person);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such person");
                Restricted<LocalDate> birthDate = access.can(Permission.PROFILE_READ_BIRTH_DATE, person)
                        ? Restricted.of(rs.getObject("birth_date", LocalDate.class)) : Restricted.hidden();
                Restricted<Profile.LicenseData> license = access.can(Permission.PROFILE_READ_LICENSE, person)
                        ? Restricted.of(new Profile.LicenseData(rs.getObject("license_since", LocalDate.class),
                        rs.getString("comfort_class"), rs.getInt("comfort_seats"))) : Restricted.hidden();
                Restricted<Place> home = Restricted.hidden();
                if (access.can(Permission.PROFILE_READ_HOME, person)) {
                    BigDecimal lat = rs.getBigDecimal("home_lat");
                    home = Restricted.of(lat == null ? null
                            : new Place(rs.getString("home_address"), lat, rs.getBigDecimal("home_lng")));
                }
                Restricted<List<Diet>> diets = access.can(Permission.PROFILE_READ_DIET, person)
                        ? Restricted.of(dietsOf(c, person)) : Restricted.hidden();
                return new Versioned<>(new Profile(new PersonId(person), rs.getString("short_name"),
                        rs.getString("first_name"), rs.getString("last_name"), birthDate, license, home, diets),
                        rs.getInt("version"));
            }
        }
    }

    private static List<Diet> dietsOf(Connection c, long person) throws SQLException {
        List<Diet> diets = new ArrayList<>();
        try (PreparedStatement st = c.prepareStatement(
                "SELECT d.id, d.description FROM person_diet pd JOIN diet d ON d.id = pd.diet_id WHERE pd.person_id = ? ORDER BY d.id")) {
            st.setLong(1, person);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) diets.add(new Diet(new DietId(rs.getLong(1)), rs.getString(2)));
            }
        }
        return diets;
    }

    @Override
    public Versioned<Profile> updateProfile(PersonId actor, PersonId person, ProfileUpdate u, int expectedVersion) {
        if (!actor.equals(person)) throw new ForbiddenException("Only the person themselves can change their data");
        String firstName = Checks.text("firstName", u.firstName(), true);
        String lastName = Checks.text("lastName", u.lastName(), true);
        Checks.require(u.birthDate() != null && u.birthDate().isBefore(LocalDate.now()), "birthDate", "must be in the past");
        Checks.require(u.licenseSince().isEmpty() || (u.licenseSince().get().isAfter(u.birthDate())
                && !u.licenseSince().get().isAfter(LocalDate.now())), "licenseSince", "must be after the birth date and not in the future");
        Checks.require(u.comfortClass() != null && u.comfortClass().length() == 1 && CLASSES.contains(u.comfortClass()),
                "comfortClass", "must be a class from A to H");
        Checks.require(u.comfortSeats() > 0 && u.comfortSeats() < 100, "comfortSeats", "must be positive");
        Optional<Place> home = u.home().map(h -> Checks.place("home", h));

        return Tx.write(dataSource, c -> {
            try (PreparedStatement st = c.prepareStatement("""
                    UPDATE person SET first_name = ?, last_name = ?, birth_date = ?, license_since = ?,
                        comfort_class = ?::vehicle_class, comfort_seats = ?, home_address = ?, home_lat = ?, home_lng = ?,
                        version = version + 1, updated_at = now(), updated_by = ?
                    WHERE id = ? AND version = ?""")) {
                st.setString(1, firstName);
                st.setString(2, lastName);
                st.setObject(3, u.birthDate());
                st.setObject(4, u.licenseSince().orElse(null));
                st.setString(5, u.comfortClass());
                st.setInt(6, u.comfortSeats());
                st.setString(7, home.map(Place::address).orElse(null));
                st.setBigDecimal(8, home.map(Place::latitude).orElse(null));
                st.setBigDecimal(9, home.map(Place::longitude).orElse(null));
                st.setLong(10, actor.value());
                st.setLong(11, person.value());
                st.setInt(12, expectedVersion);
                if (st.executeUpdate() == 0) throw missingOrChanged(c, "person", person.value());
            }
            replaceDiets(c, person.value(), u);
            return readProfile(c, Access.of(c, actor.value()), person.value());
        });
    }

    private static void replaceDiets(Connection c, long person, ProfileUpdate u) throws SQLException {
        try (PreparedStatement del = c.prepareStatement("DELETE FROM person_diet WHERE person_id = ?");
             PreparedStatement ins = c.prepareStatement("INSERT INTO person_diet (person_id, diet_id) SELECT ?, id FROM diet WHERE id = ?")) {
            del.setLong(1, person);
            del.executeUpdate();
            for (DietId diet : u.diets()) {
                ins.setLong(1, person);
                ins.setLong(2, diet.value());
                if (ins.executeUpdate() == 0) throw new ValidationException("diets", "unknown diet " + diet.value());
            }
        }
    }

    /** After an update touched no row: the row is gone, or its version is not the one the caller read. */
    static RuntimeException missingOrChanged(Connection c, String table, long id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT 1 FROM " + table + " WHERE id = ?")) {
            st.setLong(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? new ConflictException("The " + table + " was changed by somebody else; reload it")
                        : new NotFoundException("No such " + table);
            }
        }
    }

    @Override
    public List<Versioned<CarData>> cars(PersonId actor, PersonId owner) {
        return Tx.read(dataSource, c -> {
            if (!Access.of(c, actor.value()).can(Permission.PROFILE_READ_CARS, owner.value())) {
                throw new ForbiddenException("No right to see the cars of this person");
            }
            List<Versioned<CarData>> cars = new ArrayList<>();
            try (PreparedStatement st = c.prepareStatement(
                    "SELECT id, owner, seats, drive::text, make, priority, electric_range_km, cost_per_km, version "
                            + "FROM car WHERE owner = ? ORDER BY priority, id")) {
                st.setLong(1, owner.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) cars.add(car(rs));
                }
            }
            return cars;
        });
    }

    private static Versioned<CarData> car(ResultSet rs) throws SQLException {
        int range = rs.getInt(7);
        Optional<Integer> electricRange = rs.wasNull() ? Optional.empty() : Optional.of(range);
        return new Versioned<>(new CarData(new CarId(rs.getLong(1)), new PersonId(rs.getLong(2)), rs.getInt(3),
                Drive.valueOf(rs.getString(4).toUpperCase()), rs.getString(5), rs.getInt(6), electricRange,
                rs.getBigDecimal(8)), rs.getInt(9));
    }

    @Override
    public Versioned<CarData> saveCar(PersonId actor, CarUpdate car, Integer expectedVersion) {
        if (!actor.equals(car.owner())) throw new ForbiddenException("Only the owner can change their cars");
        Checks.require(car.id().isPresent() == (expectedVersion != null), "id", "an existing car needs its id and version");
        Checks.require(car.seats() > 0 && car.seats() < 100, "seats", "must be positive");
        String make = Checks.text("make", car.make(), true);
        Checks.require(car.priority() >= 1, "priority", "must be at least 1");
        Checks.require(car.costPerKm() != null && car.costPerKm().signum() >= 0 && car.costPerKm().compareTo(BigDecimal.valueOf(100)) < 0,
                "costPerKm", "must be between 0 and 99.99");
        Checks.require((car.drive() == Drive.ELECTRIC) == car.electricRangeKm().isPresent(), "electricRangeKm",
                "is needed for electric cars and only for them");
        Checks.require(car.electricRangeKm().isEmpty() || car.electricRangeKm().get() > 0, "electricRangeKm", "must be positive");
        BigDecimal cost = car.costPerKm().setScale(2, java.math.RoundingMode.HALF_UP);

        return Tx.write(dataSource, c -> {
            long id;
            int version;
            if (expectedVersion == null) {
                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO car (owner, seats, drive, make, priority, electric_range_km, cost_per_km) "
                                + "VALUES (?, ?, ?::drive_type, ?, ?, ?, ?) RETURNING id")) {
                    bind(st, car, make, cost);
                    try (ResultSet rs = st.executeQuery()) {
                        rs.next();
                        id = rs.getLong(1);
                        version = 0;
                    }
                }
            } else {
                id = car.id().orElseThrow().value();
                requireOwner(c, id, actor);
                try (PreparedStatement st = c.prepareStatement(
                        "UPDATE car SET seats = ?, drive = ?::drive_type, make = ?, priority = ?, electric_range_km = ?, "
                                + "cost_per_km = ?, version = version + 1, updated_at = now() WHERE id = ? AND version = ?")) {
                    st.setInt(1, car.seats());
                    st.setString(2, car.drive().name().toLowerCase());
                    st.setString(3, make);
                    st.setInt(4, car.priority());
                    st.setObject(5, car.electricRangeKm().orElse(null));
                    st.setBigDecimal(6, cost);
                    st.setLong(7, id);
                    st.setInt(8, expectedVersion);
                    if (st.executeUpdate() == 0) throw missingOrChanged(c, "car", id);
                }
                version = expectedVersion + 1;
            }
            return new Versioned<>(new CarData(new CarId(id), car.owner(), car.seats(), car.drive(), make, car.priority(),
                    car.electricRangeKm(), cost), version);
        });
    }

    private static void bind(PreparedStatement st, CarUpdate car, String make, BigDecimal cost) throws SQLException {
        st.setLong(1, car.owner().value());
        st.setInt(2, car.seats());
        st.setString(3, car.drive().name().toLowerCase());
        st.setString(4, make);
        st.setInt(5, car.priority());
        st.setObject(6, car.electricRangeKm().orElse(null));
        st.setBigDecimal(7, cost);
    }

    private static void requireOwner(Connection c, long car, PersonId actor) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT owner FROM car WHERE id = ?")) {
            st.setLong(1, car);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such car");
                if (rs.getLong(1) != actor.value()) throw new ForbiddenException("Only the owner can change their cars");
            }
        }
    }

    @Override
    public void deleteCar(PersonId actor, CarId car, int expectedVersion) {
        Tx.write(dataSource, c -> {
            requireOwner(c, car.value(), actor);
            try (PreparedStatement st = c.prepareStatement("DELETE FROM car WHERE id = ? AND version = ?")) {
                st.setLong(1, car.value());
                st.setInt(2, expectedVersion);
                if (st.executeUpdate() == 0) throw missingOrChanged(c, "car", car.value());
            }
            return null;
        });
    }
}
