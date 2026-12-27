package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.Permission;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What one actor may do, resolved once per call. A person may do everything with their own data; over others only what
 * their roles allow, for everybody or for the members and coaches of one team.
 */
final class Access {
    /** The teams a permission applies to: all of them, or a set. */
    record Scope(boolean all, Set<Long> teams) {
        boolean covers(long team) {
            return all || teams.contains(team);
        }

        boolean isEmpty() {
            return !all && teams.isEmpty();
        }
    }

    private final Connection connection;
    private final long actor;
    private final Map<Permission, Scope> grants = new EnumMap<>(Permission.class);
    private final Map<Long, Set<Long>> teamsOfPerson = new HashMap<>();

    private Access(Connection connection, long actor) {
        this.connection = connection;
        this.actor = actor;
    }

    static Access of(Connection connection, long actor) throws SQLException {
        Access access = new Access(connection, actor);
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT rp.permission, pr.team FROM person_role pr JOIN role_permission rp ON rp.role = pr.role "
                        + "WHERE pr.person = ?")) {
            st.setLong(1, actor);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    Permission permission = Permission.valueOf(rs.getString(1));
                    long team = rs.getLong(2);
                    boolean everybody = rs.wasNull();
                    Scope old = access.grants.get(permission);
                    Set<Long> teams = new HashSet<>(old == null ? Set.of() : old.teams());
                    if (!everybody) teams.add(team);
                    access.grants.put(permission, new Scope(everybody || (old != null && old.all()), teams));
                }
            }
        }
        return access;
    }

    long actor() {
        return actor;
    }

    boolean isSelf(long person) {
        return person == actor;
    }

    Scope scope(Permission permission) {
        return grants.getOrDefault(permission, new Scope(false, Set.of()));
    }

    /** For everybody, not just for a team. */
    boolean canEverywhere(Permission permission) {
        return scope(permission).all();
    }

    boolean canForTeam(Permission permission, long team) {
        return scope(permission).covers(team);
    }

    /** Over this person: their own data, or granted for everybody, or granted for a team the person belongs to. */
    boolean can(Permission permission, long person) throws SQLException {
        if (isSelf(person)) return true;
        Scope scope = scope(permission);
        if (scope.all()) return true;
        if (scope.isEmpty()) return false;
        return teamsOf(person).stream().anyMatch(scope.teams()::contains);
    }

    private Set<Long> teamsOf(long person) throws SQLException {
        Set<Long> cached = teamsOfPerson.get(person);
        if (cached != null) return cached;
        Set<Long> teams = new HashSet<>();
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT team FROM member WHERE person = ? UNION SELECT team FROM coach WHERE person = ?")) {
            st.setLong(1, person);
            st.setLong(2, person);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) teams.add(rs.getLong(1));
            }
        }
        teamsOfPerson.put(person, teams);
        return teams;
    }
}
