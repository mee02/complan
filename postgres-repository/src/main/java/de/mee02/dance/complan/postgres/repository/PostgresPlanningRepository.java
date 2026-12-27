package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.model.Competition;
import de.mee02.dance.complan.model.DriverRequirement;
import de.mee02.dance.complan.model.Event;
import de.mee02.dance.complan.model.Location;
import de.mee02.dance.complan.model.Participation;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PlanningRepository;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.Repository;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.model.Team;

import java.math.BigDecimal;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * {@link PlanningRepository} reading from the schema created by the migrations in {@code db/migration} (this module's
 * resources). It only ever reads, in one snapshot, so that people editing at the same time cannot make it see half
 * of a change. The connection is configured as described in {@link Database}.
 *
 * <p>The planner plans the lineup (the competition's people) of the people who have answered for the event. Whoever is
 * in a lineup without an answer, or answered "no" for a competition they are in, is reported by
 * {@link #warnings(String)}; "maybe" is not planned. People are identified by their short name; first and last name
 * are loaded but not part of a person's identity.
 */
public class PostgresPlanningRepository implements PlanningRepository {
    private final DataSource dataSource;

    /** Reads the connection settings as described in {@link Database}. */
    public PostgresPlanningRepository() {
        this(Database.dataSource());
    }

    public PostgresPlanningRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Event loadEvent(String name) {
        return Tx.read(dataSource, connection -> {
            Map<Long, Person> people = loadPeople(connection);

            long eventId;
            Location venue;
            try (PreparedStatement st = connection.prepareStatement(
                    "SELECT e.id, p.name, p.lat, p.lng FROM event e JOIN place p ON p.id = e.venue WHERE e.name = ?")) {
                st.setString(1, name);
                try (ResultSet rs = st.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("No event named " + name);
                    eventId = rs.getLong(1);
                    venue = new Location(rs.getString(2), rs.getBigDecimal(3), rs.getBigDecimal(4));
                }
            }

            return new Event(venue, loadParticipations(connection, eventId, people),
                    loadCompetitions(connection, eventId, people, loadTeams(connection, people)));
        });
    }

    /** What is wrong with the data of the event for planning; empty if nothing. */
    public List<String> warnings(String eventName) {
        return Tx.read(dataSource, connection -> {
            List<String> warnings = new ArrayList<>();
            try (PreparedStatement st = connection.prepareStatement("""
                    SELECT p.short_name, c.starts_at, t.letter,
                           pa.person IS NOT NULL AS answered, ca.answer::text
                    FROM competition_person cp
                    JOIN competition c ON c.id = cp.competition
                    JOIN event e ON e.id = c.event
                    JOIN team t ON t.id = c.team
                    JOIN person p ON p.id = cp.person
                    LEFT JOIN participation pa ON pa.event = e.id AND pa.person = cp.person
                    LEFT JOIN competition_availability ca ON ca.competition = c.id AND ca.person = cp.person
                    WHERE e.name = ? ORDER BY c.starts_at, p.short_name""")) {
                st.setString(1, eventName);
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) {
                        String where = "competition of team %s at %s".formatted(rs.getString(3), rs.getObject(2, LocalDateTime.class));
                        if (!rs.getBoolean(4)) {
                            warnings.add("%s is in the lineup of the %s but has not answered for the event".formatted(rs.getString(1).trim(), where));
                        }
                        if ("no".equals(rs.getString(5))) {
                            warnings.add("%s is in the lineup of the %s but said they cannot come".formatted(rs.getString(1).trim(), where));
                        }
                    }
                }
            }
            return warnings;
        });
    }

    @Override
    public Repository<StadtmobilCar> stadtmobilTemplates() {
        Set<StadtmobilCar> templates = Tx.read(dataSource, connection -> {
            Set<StadtmobilCar> result = new HashSet<>();
            try (PreparedStatement st = connection.prepareStatement(
                    "SELECT id, vehicle_class::text, seats, electric, min_age, min_license_years, copies "
                            + "FROM stadtmobil_template ORDER BY id");
                 ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong(1);
                    StadtmobilCar.Type type = StadtmobilCar.Type.valueOf(rs.getString(2));
                    int seats = rs.getInt(3);
                    boolean electric = rs.getBoolean(4);
                    DriverRequirement requirement = new DriverRequirement(rs.getInt(5), rs.getInt(6));
                    for (int copy = 1; copy <= rs.getInt(7); copy++) {
                        String plate = "T%d-%s%d%s-%d".formatted(id, type, seats, electric ? "e" : "", copy);
                        StadtmobilCar car = electric ? StadtmobilCar.electric(seats, type, plate) : new StadtmobilCar(seats, type, plate);
                        result.add(car.requiring(requirement));
                    }
                }
            }
            return result;
        });
        return () -> templates;
    }

    /** All people with their private cars, by database id. */
    private static Map<Long, Person> loadPeople(Connection connection) throws SQLException {
        Map<Long, Person> people = new HashMap<>();
        Map<Long, Set<PrivateCar>> cars = new HashMap<>();
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT id, short_name, first_name, last_name, birth_date, license_since, comfort_class::text, "
                        + "comfort_seats, home_lat, home_lng FROM person");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong("id");
                String shortName = rs.getString("short_name").trim();
                Set<PrivateCar> ownedCars = new HashSet<>();
                BigDecimal lat = rs.getBigDecimal("home_lat");
                Optional<Location> home = lat == null ? Optional.empty()
                        : Optional.of(new Location("Home of " + shortName, lat, rs.getBigDecimal("home_lng")));
                cars.put(id, ownedCars);
                people.put(id, new Person(shortName, ownedCars, rs.getObject("birth_date", LocalDate.class),
                        Optional.ofNullable(rs.getObject("license_since", LocalDate.class)),
                        StadtmobilCar.Type.valueOf(rs.getString("comfort_class")), rs.getInt("comfort_seats"),
                        home, rs.getString("first_name"), rs.getString("last_name")));
            }
        }
        // the cars point to their owner, and the owner to the cars: so they are added after the people exist
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT owner, seats, electric_range_km, cost_per_km, priority FROM car");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                long owner = rs.getLong("owner");
                int range = rs.getInt("electric_range_km");
                Optional<Integer> electricRange = rs.wasNull() ? Optional.empty() : Optional.of(range);
                cars.get(owner).add(new PrivateCar(people.get(owner), rs.getInt("seats"), rs.getBigDecimal("cost_per_km"),
                        electricRange, rs.getInt("priority")));
            }
        }
        return people;
    }

    private static Map<Long, Team> loadTeams(Connection connection, Map<Long, Person> people) throws SQLException {
        Map<Long, Set<Person>> dancers = new HashMap<>();
        Map<Long, Set<Person>> coaches = new HashMap<>();
        collect(connection, "SELECT team, person FROM member", people, dancers);
        collect(connection, "SELECT team, person FROM coach", people, coaches);
        Map<Long, Team> teams = new HashMap<>();
        try (PreparedStatement st = connection.prepareStatement("SELECT id, letter FROM team");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong(1);
                teams.put(id, new Team(rs.getString(2).charAt(0), dancers.getOrDefault(id, Set.of()), coaches.getOrDefault(id, Set.of())));
            }
        }
        return teams;
    }

    private static Set<Competition> loadCompetitions(Connection connection, long eventId, Map<Long, Person> people,
                                                     Map<Long, Team> teams) throws SQLException {
        Map<Long, Set<Person>> participants = new HashMap<>();
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT cp.competition, cp.person FROM competition_person cp "
                        + "JOIN competition c ON c.id = cp.competition WHERE c.event = ?")) {
            st.setLong(1, eventId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    participants.computeIfAbsent(rs.getLong(1), k -> new LinkedHashSet<>()).add(people.get(rs.getLong(2)));
                }
            }
        }
        Set<Competition> competitions = new HashSet<>();
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT id, team, starts_at, ends_at FROM competition WHERE event = ?")) {
            st.setLong(1, eventId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    competitions.add(new Competition(teams.get(rs.getLong(2)),
                            participants.getOrDefault(rs.getLong(1), Set.of()),
                            rs.getObject(3, LocalDateTime.class), rs.getObject(4, LocalDateTime.class)));
                }
            }
        }
        return competitions;
    }

    private static Set<Participation> loadParticipations(Connection connection, long eventId, Map<Long, Person> people)
            throws SQLException {
        Set<Participation> participations = new HashSet<>();
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT pa.person, pa.provides_car, pa.stays_overnight, pa.needs_hotel, pa.travels_there_with_team, "
                        + "pa.travels_back_with_team, cf.name, cf.lat, cf.lng, gt.name, gt.lat, gt.lng "
                        + "FROM participation pa "
                        + "LEFT JOIN place cf ON cf.id = pa.coming_from LEFT JOIN place gt ON gt.id = pa.going_to "
                        + "WHERE pa.event = ?")) {
            st.setLong(1, eventId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    participations.add(new Participation(people.get(rs.getLong(1)), rs.getBoolean(2), rs.getBoolean(3),
                            rs.getBoolean(4), rs.getBoolean(5), rs.getBoolean(6),
                            place(rs, 7), place(rs, 10)));
                }
            }
        }
        return participations;
    }

    /** The place in the three columns starting at {@code first}; none means the default, Südwerk Karlsruhe. */
    private static Location place(ResultSet rs, int first) throws SQLException {
        String name = rs.getString(first);
        return name == null ? Location.SUEDWERK_KARLSRUHE
                : new Location(name, rs.getBigDecimal(first + 1), rs.getBigDecimal(first + 2));
    }

    private static void collect(Connection connection, String sql, Map<Long, Person> people, Map<Long, Set<Person>> into)
            throws SQLException {
        try (PreparedStatement st = connection.prepareStatement(sql); ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                into.computeIfAbsent(rs.getLong(1), k -> new LinkedHashSet<>()).add(people.get(rs.getLong(2)));
            }
        }
    }
}
