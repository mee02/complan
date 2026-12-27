package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.Answer;
import de.mee02.dance.complan.registration.api.Availability;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.CompetitionInfo;
import de.mee02.dance.complan.registration.api.ConflictException;
import de.mee02.dance.complan.registration.api.EventAnswer;
import de.mee02.dance.complan.registration.api.EventClosedException;
import de.mee02.dance.complan.registration.api.EventForm;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.EventSummary;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.RegistrationRepository;
import de.mee02.dance.complan.registration.api.TeamId;
import de.mee02.dance.complan.registration.api.Versioned;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link RegistrationRepository} on the Postgres schema. The clock is the database's. */
public class PostgresRegistrationRepository implements RegistrationRepository {
    private static final String SUMMARY = """
            SELECT e.id, e.name, v.name, min(c.starts_at), e.registration_deadline, e.plan_locked,
                   NOT e.plan_locked AND (e.registration_deadline IS NULL OR now() < e.registration_deadline) AS open,
                   EXISTS (SELECT 1 FROM participation pa WHERE pa.event = e.id AND pa.person = ?) AS answered
            FROM event e JOIN place v ON v.id = e.venue JOIN competition c ON c.event = e.id
            """;
    private static final String SUMMARY_GROUP = " GROUP BY e.id, v.name";

    private final DataSource dataSource;

    public PostgresRegistrationRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<EventSummary> events(PersonId person) {
        return Tx.read(dataSource, c -> {
            List<EventSummary> events = new ArrayList<>();
            try (PreparedStatement st = c.prepareStatement(SUMMARY + SUMMARY_GROUP
                    + " HAVING max(c.ends_at) > localtimestamp ORDER BY min(c.starts_at), e.id")) {
                st.setLong(1, person.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) events.add(summary(rs));
                }
            }
            return events;
        });
    }

    /** The event as the person sees it. */
    static EventSummary summaryOf(Connection c, long person, long event) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(SUMMARY + " WHERE e.id = ?" + SUMMARY_GROUP)) {
            st.setLong(1, person);
            st.setLong(2, event);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such event");
                return summary(rs);
            }
        }
    }

    private static EventSummary summary(ResultSet rs) throws SQLException {
        Timestamp deadline = rs.getTimestamp(5);
        return new EventSummary(new EventId(rs.getLong(1)), rs.getString(2), rs.getString(3),
                rs.getObject(4, LocalDateTime.class), Optional.ofNullable(deadline).map(Timestamp::toInstant),
                rs.getBoolean(6), rs.getBoolean(7), rs.getBoolean(8));
    }

    @Override
    public EventForm form(PersonId actor, EventId event) {
        return Tx.read(dataSource, c -> {
            EventSummary summary = summaryOf(c, actor.value(), event.value());
            List<CompetitionInfo> competitions = new ArrayList<>();
            try (PreparedStatement st = c.prepareStatement("""
                    SELECT c.id, c.team, t.letter, c.starts_at, c.ends_at,
                           EXISTS (SELECT 1 FROM competition_person cp WHERE cp.competition = c.id AND cp.person = ?),
                           ca.answer::text, ca.comment, ca.version
                    FROM competition c JOIN team t ON t.id = c.team
                    LEFT JOIN competition_availability ca ON ca.competition = c.id AND ca.person = ?
                    WHERE c.event = ? ORDER BY c.starts_at, c.id""")) {
                st.setLong(1, actor.value());
                st.setLong(2, actor.value());
                st.setLong(3, event.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) {
                        Optional<Versioned<Availability>> availability = rs.getString(7) == null ? Optional.empty()
                                : Optional.of(new Versioned<>(new Availability(Answer.valueOf(rs.getString(7).toUpperCase()),
                                Optional.ofNullable(rs.getString(8))), rs.getInt(9)));
                        competitions.add(new CompetitionInfo(new CompetitionId(rs.getLong(1)), new TeamId(rs.getLong(2)),
                                rs.getString(3), rs.getObject(4, LocalDateTime.class), rs.getObject(5, LocalDateTime.class),
                                rs.getBoolean(6), availability));
                    }
                }
            }
            return new EventForm(summary, competitions, answer(c, event.value(), actor.value()));
        });
    }

    private static Optional<Versioned<EventAnswer>> answer(Connection c, long event, long person) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("""
                SELECT pa.provides_car, pa.stays_overnight, pa.needs_hotel, pa.travels_there_with_team, pa.travels_back_with_team,
                       cf.address, cf.name, cf.lat, cf.lng, gt.address, gt.name, gt.lat, gt.lng, pa.comment, pa.version
                FROM participation pa
                LEFT JOIN place cf ON cf.id = pa.coming_from LEFT JOIN place gt ON gt.id = pa.going_to
                WHERE pa.event = ? AND pa.person = ?""")) {
            st.setLong(1, event);
            st.setLong(2, person);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Versioned<>(new EventAnswer(rs.getBoolean(1), rs.getBoolean(2), rs.getBoolean(3),
                        rs.getBoolean(4), rs.getBoolean(5), place(rs, 6), place(rs, 10),
                        Optional.ofNullable(rs.getString(14))), rs.getInt(15)));
            }
        }
    }

    /** The place in the four columns starting at {@code first}: address (or else name), name, lat, lng; none is the default. */
    private static Optional<Place> place(ResultSet rs, int first) throws SQLException {
        BigDecimal lat = rs.getBigDecimal(first + 2);
        if (lat == null) return Optional.empty();
        String address = rs.getString(first);
        return Optional.of(new Place(address != null ? address : rs.getString(first + 1), lat, rs.getBigDecimal(first + 3)));
    }

    @Override
    public Versioned<EventAnswer> saveEventAnswer(PersonId actor, EventId event, EventAnswer a, Integer expectedVersion) {
        Checks.require(a.staysOvernight() || !a.needsHotel(), "needsHotel", "a hotel is only needed when staying overnight");
        Optional<Place> comingFrom = a.comingFrom().map(p -> Checks.place("comingFrom", p));
        Optional<Place> goingTo = a.goingTo().map(p -> Checks.place("goingTo", p));
        String comment = Checks.text("comment", a.comment().orElse(null), false);

        return Tx.write(dataSource, c -> {
            requireOpen(c, event.value());
            Long from = comingFrom.isPresent() ? Places.idOf(c, comingFrom.get()) : null;
            Long to = goingTo.isPresent() ? Places.idOf(c, goingTo.get()) : null;
            int version;
            if (expectedVersion == null) {
                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO participation (event, person, provides_car, stays_overnight, needs_hotel, "
                                + "travels_there_with_team, travels_back_with_team, coming_from, going_to, comment) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    st.setLong(1, event.value());
                    st.setLong(2, actor.value());
                    bind(st, 3, a, from, to, comment);
                    st.executeUpdate();   // an answer that exists already: unique violation, reported as a conflict
                }
                version = 0;
            } else {
                try (PreparedStatement st = c.prepareStatement(
                        "UPDATE participation SET provides_car = ?, stays_overnight = ?, needs_hotel = ?, "
                                + "travels_there_with_team = ?, travels_back_with_team = ?, coming_from = ?, going_to = ?, "
                                + "comment = ?, answered_at = now(), version = version + 1 WHERE event = ? AND person = ? AND version = ?")) {
                    bind(st, 1, a, from, to, comment);
                    st.setLong(9, event.value());
                    st.setLong(10, actor.value());
                    st.setInt(11, expectedVersion);
                    if (st.executeUpdate() == 0) {
                        throw answer(c, event.value(), actor.value()).isPresent()
                                ? new ConflictException("The answer was changed by somebody else; reload it")
                                : new NotFoundException("No answer to change");
                    }
                }
                version = expectedVersion + 1;
            }
            return new Versioned<>(new EventAnswer(a.providesCar(), a.staysOvernight(), a.needsHotel(),
                    a.travelsThereWithTeam(), a.travelsBackWithTeam(), comingFrom, goingTo, Optional.ofNullable(comment)), version);
        });
    }

    private static void bind(PreparedStatement st, int first, EventAnswer a, Long from, Long to, String comment) throws SQLException {
        st.setBoolean(first, a.providesCar());
        st.setBoolean(first + 1, a.staysOvernight());
        st.setBoolean(first + 2, a.needsHotel());
        st.setBoolean(first + 3, a.travelsThereWithTeam());
        st.setBoolean(first + 4, a.travelsBackWithTeam());
        st.setObject(first + 5, from);
        st.setObject(first + 6, to);
        st.setString(first + 7, comment);
    }

    @Override
    public Versioned<Availability> saveAvailability(PersonId actor, CompetitionId competition, Availability a,
                                                    Integer expectedVersion) {
        String comment = Checks.text("comment", a.comment().orElse(null), false);
        return Tx.write(dataSource, c -> {
            long event;
            try (PreparedStatement st = c.prepareStatement("SELECT event FROM competition WHERE id = ?")) {
                st.setLong(1, competition.value());
                try (ResultSet rs = st.executeQuery()) {
                    if (!rs.next()) throw new NotFoundException("No such competition");
                    event = rs.getLong(1);
                }
            }
            requireOpen(c, event);
            int version;
            if (expectedVersion == null) {
                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO competition_availability (competition, person, answer, comment) VALUES (?, ?, ?::availability, ?)")) {
                    st.setLong(1, competition.value());
                    st.setLong(2, actor.value());
                    st.setString(3, a.answer().name().toLowerCase());
                    st.setString(4, comment);
                    st.executeUpdate();
                }
                version = 0;
            } else {
                try (PreparedStatement st = c.prepareStatement(
                        "UPDATE competition_availability SET answer = ?::availability, comment = ?, answered_at = now(), "
                                + "version = version + 1 WHERE competition = ? AND person = ? AND version = ?")) {
                    st.setString(1, a.answer().name().toLowerCase());
                    st.setString(2, comment);
                    st.setLong(3, competition.value());
                    st.setLong(4, actor.value());
                    st.setInt(5, expectedVersion);
                    if (st.executeUpdate() == 0) throw new ConflictException("The answer was changed or does not exist; reload it");
                }
                version = expectedVersion + 1;
            }
            return new Versioned<>(new Availability(a.answer(), Optional.ofNullable(comment)), version);
        });
    }

    /** Throws if answers cannot be changed now (locked or after the deadline), and locks the event row against a concurrent lock. */
    private static void requireOpen(Connection c, long event) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT plan_locked, registration_deadline IS NOT NULL AND now() >= registration_deadline "
                        + "FROM event WHERE id = ? FOR SHARE")) {
            st.setLong(1, event);
            try (ResultSet rs = st.executeQuery()) {
                if (!rs.next()) throw new NotFoundException("No such event");
                if (rs.getBoolean(1)) throw new EventClosedException("The plan is locked");
                if (rs.getBoolean(2)) throw new EventClosedException("The registration deadline has passed");
            }
        }
    }
}
