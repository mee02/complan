package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.Place;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Free-text places in the {@code place} table. */
final class Places {
    private Places() {
    }

    /** The id of the place with this address and position; a new one if there is none. */
    static long idOf(Connection c, Place place) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT id FROM place WHERE name = ? AND lat = ? AND lng = ?")) {
            st.setString(1, place.address());
            st.setBigDecimal(2, place.latitude());
            st.setBigDecimal(3, place.longitude());
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        }
        // the name of a place is unique: the same words for a different position get the position appended
        String name = place.address();
        try (PreparedStatement st = c.prepareStatement("SELECT 1 FROM place WHERE name = ?")) {
            st.setString(1, name);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) name = "%s @%s,%s".formatted(name, place.latitude(), place.longitude());
            }
        }
        try (PreparedStatement st = c.prepareStatement(
                "INSERT INTO place (name, address, lat, lng) VALUES (?, ?, ?, ?) RETURNING id")) {
            st.setString(1, name);
            st.setString(2, place.address());
            st.setBigDecimal(3, place.latitude());
            st.setBigDecimal(4, place.longitude());
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }
}
