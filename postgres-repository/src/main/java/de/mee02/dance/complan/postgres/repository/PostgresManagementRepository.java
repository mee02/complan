package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.Answer;
import de.mee02.dance.complan.registration.api.CompetitionId;
import de.mee02.dance.complan.registration.api.EventId;
import de.mee02.dance.complan.registration.api.ForbiddenException;
import de.mee02.dance.complan.registration.api.ManagementRepository;
import de.mee02.dance.complan.registration.api.NotFoundException;
import de.mee02.dance.complan.registration.api.Overview;
import de.mee02.dance.complan.registration.api.OverviewRow;
import de.mee02.dance.complan.registration.api.Permission;
import de.mee02.dance.complan.registration.api.PersonId;
import de.mee02.dance.complan.registration.api.Role;
import de.mee02.dance.complan.registration.api.RoleId;
import de.mee02.dance.complan.registration.api.TeamId;
import de.mee02.dance.complan.registration.api.ValidationException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** {@link ManagementRepository} on the Postgres schema. */
public class PostgresManagementRepository implements ManagementRepository {
    private final DataSource dataSource;

    public PostgresManagementRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Overview overview(PersonId actor, EventId event) {
        return Tx.read(dataSource, c -> {
            Access.Scope scope = Access.of(c, actor.value()).scope(Permission.RESPONSES_READ);
            if (scope.isEmpty()) throw new ForbiddenException("No right to see the answers");
            var summary = PostgresRegistrationRepository.summaryOf(c, actor.value(), event.value());

            // the competitions of the event that the actor looks after
            List<Long> competitions = new ArrayList<>();
            Set<Long> teams = new HashSet<>();
            try (PreparedStatement st = c.prepareStatement("SELECT id, team FROM competition WHERE event = ? ORDER BY starts_at, id")) {
                st.setLong(1, event.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) {
                        if (scope.covers(rs.getLong(2))) {
                            competitions.add(rs.getLong(1));
                            teams.add(rs.getLong(2));
                        }
                    }
                }
            }
            // the people: those of the teams, plus anybody in a lineup or with an availability
            Map<Long, OverviewRow> rows = new LinkedHashMap<>();
            try (PreparedStatement st = c.prepareStatement("""
                    SELECT p.id, p.short_name, p.first_name, p.last_name,
                           EXISTS (SELECT 1 FROM participation pa WHERE pa.event = ? AND pa.person = p.id)
                    FROM person p WHERE p.id IN (
                        SELECT person FROM member WHERE team = ANY (?) UNION SELECT person FROM coach WHERE team = ANY (?)
                        UNION SELECT person FROM competition_person WHERE competition = ANY (?)
                        UNION SELECT person FROM competition_availability WHERE competition = ANY (?))
                    ORDER BY p.short_name""")) {
                var teamArray = c.createArrayOf("bigint", teams.toArray());
                var competitionArray = c.createArrayOf("bigint", competitions.toArray());
                st.setLong(1, event.value());
                st.setArray(2, teamArray);
                st.setArray(3, teamArray);
                st.setArray(4, competitionArray);
                st.setArray(5, competitionArray);
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) {
                        rows.put(rs.getLong(1), new OverviewRow(new PersonId(rs.getLong(1)), rs.getString(2).trim(),
                                rs.getString(3), rs.getString(4), rs.getBoolean(5), new HashMap<>(), new HashMap<>()));
                    }
                }
            }
            for (long competition : competitions) {
                rows.values().forEach(row -> row.inLineup().put(new CompetitionId(competition), false));
            }
            try (PreparedStatement st = c.prepareStatement(
                    "SELECT person, competition FROM competition_person WHERE competition = ANY (?)")) {
                st.setArray(1, c.createArrayOf("bigint", competitions.toArray()));
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) rows.get(rs.getLong(1)).inLineup().put(new CompetitionId(rs.getLong(2)), true);
                }
            }
            try (PreparedStatement st = c.prepareStatement(
                    "SELECT person, competition, answer::text FROM competition_availability WHERE competition = ANY (?)")) {
                st.setArray(1, c.createArrayOf("bigint", competitions.toArray()));
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) {
                        rows.get(rs.getLong(1)).availability().put(new CompetitionId(rs.getLong(2)),
                                Answer.valueOf(rs.getString(3).toUpperCase()));
                    }
                }
            }
            return new Overview(summary, List.copyOf(rows.values()));
        });
    }

    @Override
    public void setLineup(PersonId actor, CompetitionId competition, Set<PersonId> people) {
        Tx.write(dataSource, c -> {
            long team;
            try (PreparedStatement st = c.prepareStatement("SELECT team FROM competition WHERE id = ? FOR UPDATE")) {
                st.setLong(1, competition.value());
                try (ResultSet rs = st.executeQuery()) {
                    if (!rs.next()) throw new NotFoundException("No such competition");
                    team = rs.getLong(1);
                }
            }
            if (!Access.of(c, actor.value()).canForTeam(Permission.LINEUP_EDIT, team)) {
                throw new ForbiddenException("No right to change the lineup of this team");
            }
            Set<Long> wanted = new HashSet<>();
            people.forEach(p -> wanted.add(p.value()));
            Set<Long> existing = new HashSet<>();
            try (PreparedStatement st = c.prepareStatement("SELECT person FROM competition_person WHERE competition = ?")) {
                st.setLong(1, competition.value());
                try (ResultSet rs = st.executeQuery()) {
                    while (rs.next()) existing.add(rs.getLong(1));
                }
            }
            try (PreparedStatement del = c.prepareStatement("DELETE FROM competition_person WHERE competition = ? AND person = ?");
                 PreparedStatement ins = c.prepareStatement(
                         "INSERT INTO competition_person (competition, person, nominated_by) SELECT ?, id, ? FROM person WHERE id = ?")) {
                for (long person : existing) {
                    if (wanted.contains(person)) continue;
                    del.setLong(1, competition.value());
                    del.setLong(2, person);
                    del.executeUpdate();
                }
                for (long person : wanted) {
                    if (existing.contains(person)) continue;
                    ins.setLong(1, competition.value());
                    ins.setLong(2, actor.value());
                    ins.setLong(3, person);
                    if (ins.executeUpdate() == 0) throw new ValidationException("people", "unknown person " + person);
                }
            }
            return null;
        });
    }

    @Override
    public void setPlanLocked(PersonId actor, EventId event, boolean locked) {
        updateEvent(actor, event, "plan_locked = ?", st -> st.setBoolean(1, locked));
    }

    @Override
    public void setDeadline(PersonId actor, EventId event, Optional<Instant> deadline) {
        updateEvent(actor, event, "registration_deadline = ?", st -> st.setTimestamp(1, deadline.map(Timestamp::from).orElse(null)));
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement st) throws SQLException;
    }

    private void updateEvent(PersonId actor, EventId event, String set, Binder binder) {
        Tx.write(dataSource, c -> {
            if (!Access.of(c, actor.value()).canEverywhere(Permission.EVENT_LOCK)) {
                throw new ForbiddenException("No right to lock or unlock events");
            }
            try (PreparedStatement st = c.prepareStatement("UPDATE event SET " + set + " WHERE id = ?")) {
                binder.bind(st);
                st.setLong(2, event.value());
                if (st.executeUpdate() == 0) throw new NotFoundException("No such event");
            }
            return null;
        });
    }

    @Override
    public List<Role> roles() {
        return Tx.read(dataSource, c -> {
            Map<Long, String> names = new LinkedHashMap<>();
            Map<Long, Set<Permission>> permissions = new HashMap<>();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, name FROM role ORDER BY id")) {
                while (rs.next()) names.put(rs.getLong(1), rs.getString(2));
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT role, permission FROM role_permission")) {
                while (rs.next()) {
                    permissions.computeIfAbsent(rs.getLong(1), k -> new TreeSet<>()).add(Permission.valueOf(rs.getString(2)));
                }
            }
            List<Role> roles = new ArrayList<>();
            names.forEach((id, name) -> roles.add(new Role(new RoleId(id), name, permissions.getOrDefault(id, Set.of()))));
            return roles;
        });
    }

    @Override
    public void assignRole(PersonId actor, PersonId person, RoleId role, Optional<TeamId> team) {
        Tx.write(dataSource, c -> {
            requireRoleManager(c, actor);
            try (PreparedStatement st = c.prepareStatement(
                    "INSERT INTO person_role (person, role, team) VALUES (?, ?, ?) ON CONFLICT DO NOTHING")) {
                st.setLong(1, person.value());
                st.setLong(2, role.value());
                st.setObject(3, team.map(TeamId::value).orElse(null));
                st.executeUpdate();
            } catch (SQLException e) {
                if ("23503".equals(e.getSQLState())) throw new NotFoundException("Unknown person, role or team");
                throw e;
            }
            return null;
        });
    }

    @Override
    public void revokeRole(PersonId actor, PersonId person, RoleId role, Optional<TeamId> team) {
        Tx.write(dataSource, c -> {
            requireRoleManager(c, actor);
            try (PreparedStatement st = c.prepareStatement(
                    "DELETE FROM person_role WHERE person = ? AND role = ? AND team IS NOT DISTINCT FROM ?")) {
                st.setLong(1, person.value());
                st.setLong(2, role.value());
                st.setObject(3, team.map(TeamId::value).orElse(null), java.sql.Types.BIGINT);
                st.executeUpdate();
            }
            return null;
        });
    }

    private static void requireRoleManager(Connection c, PersonId actor) throws SQLException {
        if (!Access.of(c, actor.value()).canEverywhere(Permission.ROLES_MANAGE)) {
            throw new ForbiddenException("No right to manage roles");
        }
    }
}
