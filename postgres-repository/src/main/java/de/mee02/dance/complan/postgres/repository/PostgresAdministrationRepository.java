package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.AdministrationRepository;
import de.mee02.dance.complan.registration.api.CompetitionData;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.EventData;
import de.mee02.dance.complan.registration.api.EventDetails;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.League;
import de.mee02.dance.complan.registration.api.NewCompetition;
import de.mee02.dance.complan.registration.api.NewPerson;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.Permission;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.TeamId;
import de.mee02.dance.complan.registration.api.TeamInfo;
import de.mee02.dance.complan.registration.api.TeamRole;
import de.mee02.dance.complan.registration.api.ValidationException;
import de.mee02.dance.complan.registration.api.Versioned;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** {@link AdministrationRepository} on the Postgres schema. */
public class PostgresAdministrationRepository implements AdministrationRepository {
    private final DataSource dataSource;

    public PostgresAdministrationRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static void require(Connection c, PersonId actor, Permission permission) throws SQLException {
        if (!Access.of(c, actor.value()).canEverywhere(permission)) {
            throw new ForbiddenException("Missing permission " + permission);
        }
    }

    private static boolean exists(Connection c, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) st.setObject(i + 1, parameters[i]);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void delete(Connection c, String sql, long id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, id);
            st.executeUpdate();
        }
    }

    // ---- teams and people ----------------------------------------------------------------------------------------

    @Override
    public List<TeamInfo> teams() {
        return Tx.read(dataSource, c -> {
            List<TeamInfo> teams = new ArrayList<>();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, letter, league::text FROM team ORDER BY letter")) {
                while (rs.next()) teams.add(new TeamInfo(new TeamId(rs.getLong(1)), rs.getString(2).charAt(0), League.fromDbName(rs.getString(3))));
            }
            return teams;
        });
    }

    @Override
    public TeamId createTeam(PersonId actor, char letter, League league) {
        Checks.require(Character.isLetter(letter), "letter", "must be a letter");
        Checks.require(league != null, "league", "is missing");
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.PEOPLE_MANAGE);
            Checks.require(!exists(c, "SELECT 1 FROM team WHERE letter = ?", String.valueOf(letter)), "letter", "is taken by another team");
            try (PreparedStatement st = c.prepareStatement("INSERT INTO team (letter, league) VALUES (?, ?::league) RETURNING id")) {
                st.setString(1, String.valueOf(letter));
                st.setString(2, league.dbName());
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    return new TeamId(rs.getLong(1));
                }
            }
        });
    }

    @Override
    public PersonId createPerson(PersonId actor, NewPerson person) {
        String shortName = Checks.text("shortName", person.shortName(), true);
        Checks.require(shortName.matches("[\\p{L}\\p{N}]{1,4}"), "shortName", "must be one to four letters or digits");
        String firstName = Checks.text("firstName", person.firstName(), true);
        String lastName = Checks.text("lastName", person.lastName(), true);
        Checks.require(person.birthDate() != null && person.birthDate().isBefore(LocalDate.now()), "birthDate", "must be in the past");
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.PEOPLE_MANAGE);
            Checks.require(!exists(c, "SELECT 1 FROM person WHERE short_name = ?", shortName), "shortName", "is taken by another person");
            try (PreparedStatement st = c.prepareStatement(
                    "INSERT INTO person (short_name, first_name, last_name, birth_date, updated_by) VALUES (?, ?, ?, ?, ?) RETURNING id")) {
                st.setString(1, shortName);
                st.setString(2, firstName);
                st.setString(3, lastName);
                st.setObject(4, person.birthDate());
                st.setLong(5, actor.value());
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    return new PersonId(rs.getLong(1));
                }
            }
        });
    }

    @Override
    public void setTeamMembership(PersonId actor, PersonId person, TeamId team, TeamRole role, boolean member) {
        String table = role == TeamRole.COACH ? "coach" : "member";
        Tx.write(dataSource, c -> {
            require(c, actor, Permission.PEOPLE_MANAGE);
            if (!exists(c, "SELECT 1 FROM person WHERE id = ?", person.value())) throw new NotFoundException("No such person");
            if (!exists(c, "SELECT 1 FROM team WHERE id = ?", team.value())) throw new NotFoundException("No such team");
            String sql = member
                    ? "INSERT INTO " + table + " (person, team) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM " + table + " WHERE person = ? AND team = ?)"
                    : "DELETE FROM " + table + " WHERE person = ? AND team = ?";
            try (PreparedStatement st = c.prepareStatement(sql)) {
                st.setLong(1, person.value());
                st.setLong(2, team.value());
                if (member) {
                    st.setLong(3, person.value());
                    st.setLong(4, team.value());
                }
                st.executeUpdate();
            }
            return null;
        });
    }

    // ---- events ---------------------------------------------------------------------------------------------------

    @Override
    public EventId createEvent(PersonId actor, EventDetails event) {
        String name = Checks.text("name", event.name(), true);
        Place venue = Checks.place("venue", event.venue());
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            Checks.require(!exists(c, "SELECT 1 FROM event WHERE name = ?", name), "name", "is taken by another event");
            try (PreparedStatement st = c.prepareStatement("INSERT INTO event (name, venue) VALUES (?, ?) RETURNING id")) {
                st.setString(1, name);
                st.setLong(2, Places.idOf(c, venue));
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    return new EventId(rs.getLong(1));
                }
            }
        });
    }

    @Override
    public Versioned<EventData> event(EventId event) {
        return Tx.read(dataSource, c -> readEvent(c, event.value()));
    }

    private static Versioned<EventData> readEvent(Connection c, long event) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT e.name, v.address, v.name, v.lat, v.lng, e.version FROM event e JOIN place v ON v.id = e.venue WHERE e.id = ?")) {
            st.setLong(1, event);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such event");
                String address = rs.getString(2) != null ? rs.getString(2) : rs.getString(3);
                return new Versioned<>(new EventData(new EventId(event), rs.getString(1),
                        new Place(address, rs.getBigDecimal(4), rs.getBigDecimal(5))), rs.getInt(6));
            }
        }
    }

    @Override
    public Versioned<EventData> updateEvent(PersonId actor, EventId event, EventDetails details, int expectedVersion) {
        String name = Checks.text("name", details.name(), true);
        Place venue = Checks.place("venue", details.venue());
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            Checks.require(!exists(c, "SELECT 1 FROM event WHERE name = ? AND id <> ?", name, event.value()), "name", "is taken by another event");
            try (PreparedStatement st = c.prepareStatement(
                    "UPDATE event SET name = ?, venue = ?, version = version + 1 WHERE id = ? AND version = ?")) {
                st.setString(1, name);
                st.setLong(2, Places.idOf(c, venue));
                st.setLong(3, event.value());
                st.setInt(4, expectedVersion);
                if (st.executeUpdate() == 0) throw PostgresProfileRepository.missingOrChanged(c, "event", event.value());
            }
            return readEvent(c, event.value());
        });
    }

    @Override
    public void deleteEvent(PersonId actor, EventId event, int expectedVersion) {
        Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            lockEvent(c, event.value(), expectedVersion);
            Checks.require(!exists(c, "SELECT 1 FROM participation WHERE event = ?", event.value())
                    && !exists(c, "SELECT 1 FROM competition_availability ca JOIN competition co ON co.id = ca.competition WHERE co.event = ?", event.value()),
                    "event", "has answers and cannot be deleted");
            delete(c, "DELETE FROM competition_person WHERE competition IN (SELECT id FROM competition WHERE event = ?)", event.value());
            delete(c, "DELETE FROM competition WHERE event = ?", event.value());
            delete(c, "DELETE FROM event WHERE id = ?", event.value());
            return null;
        });
    }

    /** Locks the event row; throws if it is gone or not at that version. */
    private static void lockEvent(Connection c, long event, int expectedVersion) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT version FROM event WHERE id = ? FOR UPDATE")) {
            st.setLong(1, event);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such event");
                if (rs.getInt(1) != expectedVersion) throw PostgresProfileRepository.missingOrChanged(c, "event", event);
            }
        }
    }

    // ---- competitions ---------------------------------------------------------------------------------------------

    @Override
    public List<Versioned<CompetitionData>> competitions(EventId event) {
        return Tx.read(dataSource, c -> {
            if (!exists(c, "SELECT 1 FROM event WHERE id = ?", event.value())) throw new NotFoundException("No such event");
            List<Versioned<CompetitionData>> competitions = new ArrayList<>();
            try (PreparedStatement st = c.prepareStatement(
                    "SELECT id, event, team, starts_at, ends_at, version FROM competition WHERE event = ? ORDER BY starts_at, id")) {
                st.setLong(1, event.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) competitions.add(competition(rs));
                }
            }
            return competitions;
        });
    }

    private static Versioned<CompetitionData> competition(ResultSet rs) throws SQLException {
        return new Versioned<>(new CompetitionData(new CompetitionId(rs.getLong(1)), new EventId(rs.getLong(2)),
                new TeamId(rs.getLong(3)), rs.getObject(4, LocalDateTime.class), rs.getObject(5, LocalDateTime.class)), rs.getInt(6));
    }

    private static void checkTimes(LocalDateTime startsAt, LocalDateTime endsAt) {
        Checks.require(startsAt != null, "startsAt", "is missing");
        Checks.require(endsAt != null && endsAt.isAfter(startsAt), "endsAt", "must be after the start");
    }

    @Override
    public CompetitionId addCompetition(PersonId actor, EventId event, NewCompetition competition) {
        checkTimes(competition.startsAt(), competition.endsAt());
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            if (!exists(c, "SELECT 1 FROM event WHERE id = ? FOR SHARE", event.value())) throw new NotFoundException("No such event");
            Checks.require(exists(c, "SELECT 1 FROM team WHERE id = ?", competition.team().value()), "team", "does not exist");
            long id;
            try (PreparedStatement st = c.prepareStatement(
                    "INSERT INTO competition (event, team, starts_at, ends_at) VALUES (?, ?, ?, ?) RETURNING id")) {
                st.setLong(1, event.value());
                st.setLong(2, competition.team().value());
                st.setObject(3, competition.startsAt());
                st.setObject(4, competition.endsAt());
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    id = rs.getLong(1);
                }
            }
            if (competition.prefillLineup()) {
                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO competition_person (competition, person, nominated_by) "
                                + "SELECT ?, person, ? FROM (SELECT person FROM member WHERE team = ? "
                                + "UNION SELECT person FROM coach WHERE team = ?) people")) {
                    st.setLong(1, id);
                    st.setLong(2, actor.value());
                    st.setLong(3, competition.team().value());
                    st.setLong(4, competition.team().value());
                    st.executeUpdate();
                }
            }
            return new CompetitionId(id);
        });
    }

    @Override
    public Versioned<CompetitionData> updateCompetitionTimes(PersonId actor, CompetitionId competition,
                                                             LocalDateTime startsAt, LocalDateTime endsAt, int expectedVersion) {
        checkTimes(startsAt, endsAt);
        return Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            try (PreparedStatement st = c.prepareStatement(
                    "UPDATE competition SET starts_at = ?, ends_at = ?, version = version + 1 WHERE id = ? AND version = ?")) {
                st.setObject(1, startsAt);
                st.setObject(2, endsAt);
                st.setLong(3, competition.value());
                st.setInt(4, expectedVersion);
                if (st.executeUpdate() == 0) throw PostgresProfileRepository.missingOrChanged(c, "competition", competition.value());
            }
            try (PreparedStatement st = c.prepareStatement(
                    "SELECT id, event, team, starts_at, ends_at, version FROM competition WHERE id = ?")) {
                st.setLong(1, competition.value());
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    return competition(rs);
                }
            }
        });
    }

    @Override
    public void deleteCompetition(PersonId actor, CompetitionId competition, int expectedVersion) {
        Tx.write(dataSource, c -> {
            require(c, actor, Permission.EVENTS_MANAGE);
            try (PreparedStatement st = c.prepareStatement("SELECT version FROM competition WHERE id = ? FOR UPDATE")) {
                st.setLong(1, competition.value());
                try (ResultSet rs = st.executeQuery()) {
                    if (!rs.next()) throw new NotFoundException("No such competition");
                    if (rs.getInt(1) != expectedVersion) throw PostgresProfileRepository.missingOrChanged(c, "competition", competition.value());
                }
            }
            Checks.require(!exists(c, "SELECT 1 FROM competition_availability WHERE competition = ?", competition.value()),
                    "competition", "has answers and cannot be deleted");
            delete(c, "DELETE FROM competition_person WHERE competition = ?", competition.value());
            delete(c, "DELETE FROM competition WHERE id = ?", competition.value());
            return null;
        });
    }
}
