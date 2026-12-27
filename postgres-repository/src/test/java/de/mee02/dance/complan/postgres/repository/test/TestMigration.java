package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.postgres.repository.Database;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** V1 is the old German schema; this fills it with invented rows, applies V2 and V3 and checks that nothing got lost. */
public class TestMigration {
    private static DataSource db;

    @BeforeAll
    static void migrate() throws Exception {
        db = TestDatabase.create();
        Database.migrate(db, "1");
        TestDatabase.execute(db, """
                INSERT INTO unterbringung (beschreibung) VALUES ('Hotel');
                INSERT INTO person (kurzname, vorname, nachname, geburtsdatum, unterbringung) VALUES
                    ('AB', 'Erika', 'Mustermann', '2000-01-01', 1),
                    ('ABCD', 'Max', 'Musterfrau', '1999-05-05', 1);
                INSERT INTO auto (besitzer, sitze, antrieb, fabrikat, prio) VALUES
                    (1, 4, 'elektro', 'Testmodell E', 2),
                    (1, 5, 'verbrenner', 'Testmodell V', 1);
                INSERT INTO team (buchstabe, liga) VALUES ('A', 'OL');
                INSERT INTO mitglied (person, team) VALUES (1, 1);
                INSERT INTO trainer (person, team) VALUES (2, 1);
                INSERT INTO paar (person_1, person_2) VALUES (1, 2);
                INSERT INTO ernaehrung (beschreibung) VALUES ('vegetarisch');
                INSERT INTO person_ernaehrung (person_id, ernaehrung_id) VALUES (1, 1), (2, 1);
                """);
        Database.migrate(db);
    }

    private static List<String> list(String sql) throws SQLException {
        List<String> result = new ArrayList<>();
        try (Connection c = db.getConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) result.add(rs.getString(1));
        }
        return result;
    }

    @Test
    void noGermanNamesAreLeft() throws SQLException {
        List<String> german = List.of("auto", "ernaehrung", "mitglied", "paar", "person_ernaehrung", "trainer",
                "unterbringung", "ernaehrungs_zahlen");
        List<String> tables = list("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'");
        german.forEach(name -> assertFalse(tables.contains(name), name));
        assertTrue(tables.containsAll(List.of("car", "diet", "member", "couple", "person_diet", "coach", "accommodation",
                "diet_counts", "place", "event", "competition", "competition_person", "participation", "stadtmobil_template")));

        // columns, types, constraints and sequences
        assertEquals(List.of(), list("""
                SELECT table_name || '.' || column_name FROM information_schema.columns WHERE table_schema = 'public'
                AND column_name IN ('besitzer', 'sitze', 'antrieb', 'fabrikat', 'prio', 'beschreibung', 'kurzname',
                    'vorname', 'nachname', 'geburtsdatum', 'ernaehrung_id', 'buchstabe', 'liga', 'anzahl', 'ernaehrung')
                """));
        assertEquals(List.of("{electric,combustion}"), list("SELECT enum_range(NULL::drive_type)::text"));
        assertEquals(List.of("{LL,OL,RL,2BL,1BL}"), list("SELECT enum_range(NULL::league)::text"));
        assertEquals(List.of(), list("""
                SELECT conname FROM pg_constraint WHERE connamespace = 'public'::regnamespace
                AND (conname LIKE '%auto%' OR conname LIKE '%ernaehrung%' OR conname LIKE '%mitglied%' OR conname LIKE '%paar%'
                     OR conname LIKE '%trainer%' OR conname LIKE '%unterbringung%' OR conname LIKE '%kurzname%'
                     OR conname LIKE '%buchstabe%' OR conname LIKE '%besitzer%' OR conname LIKE '%sitze%' OR conname = 'comb_unique')
                """));
        assertEquals(List.of(), list("SELECT relname FROM pg_class WHERE relkind = 'S' AND relnamespace = 'public'::regnamespace "
                + "AND relname ~ '(auto|ernaehrung|mitglied|paar|trainer|unterbringung)'"));
    }

    @Test
    void theDataSurvivedTheRenames() throws SQLException {
        // 'AB' was stored blank-padded as character(4); it is a plain string now
        assertEquals(List.of("AB|Erika|Mustermann", "ABCD|Max|Musterfrau"),
                list("SELECT short_name || '|' || first_name || '|' || last_name FROM person ORDER BY id"));
        assertEquals(List.of("electric|4|Testmodell E|2", "combustion|5|Testmodell V|1"),
                list("SELECT drive || '|' || seats || '|' || make || '|' || priority FROM car WHERE make LIKE 'Testmodell%' ORDER BY id"));
        assertEquals(List.of("A|OL"), list("SELECT letter || '|' || league FROM team"));
        assertEquals(List.of("1|1", "2|1"), list("SELECT person || '|' || team FROM member UNION ALL SELECT person || '|' || team FROM coach ORDER BY 1"));
        assertEquals(List.of("2|vegetarisch"), list("SELECT person_count || '|' || diet FROM diet_counts"));
        assertEquals(List.of("Hotel"), list("SELECT description FROM accommodation"));
    }

    @Test
    void existingElectricCarsGetAPlaceholderRangeAndCombustionCarsNone() throws SQLException {
        assertEquals(List.of("150", "null"),
                list("SELECT coalesce(electric_range_km::text, 'null') FROM car WHERE make LIKE 'Testmodell%' ORDER BY id"));
        assertEquals(List.of("0.25", "0.25"), list("SELECT cost_per_km::text FROM car WHERE make LIKE 'Testmodell%' ORDER BY id"));
    }

    @Test
    void newPeopleKeepTheirDefaults() throws SQLException {
        assertEquals(List.of("null|H|5|null"), list("""
                SELECT coalesce(license_since::text, 'null') || '|' || comfort_class || '|' || comfort_seats || '|'
                       || coalesce(home_lat::text, 'null') FROM person WHERE short_name = 'AB'
                """));
    }

    @Test
    void identitiesAreStillGeneratedAfterTheSequenceRenames() throws SQLException {
        TestDatabase.execute(db, "INSERT INTO car (owner, seats, drive, make, priority) VALUES (2, 4, 'combustion', 'Neu', 3)");
        assertEquals(List.of("true"), list("SELECT (id > 2)::text FROM car WHERE make = 'Neu'"));
    }

    @Test
    void theNewConstraintsHold() {
        // an electric car needs a range, a combustion car must not have one
        assertThrows(SQLException.class, () -> TestDatabase.execute(db,
                "INSERT INTO car (owner, seats, drive, make, priority) VALUES (1, 4, 'electric', 'ohne Reichweite', 1)"));
        assertThrows(SQLException.class, () -> TestDatabase.execute(db,
                "INSERT INTO car (owner, seats, drive, make, priority, electric_range_km) VALUES (1, 4, 'combustion', 'mit Reichweite', 1, 300)"));
        // half a home location is no home location
        assertThrows(SQLException.class, () -> TestDatabase.execute(db, "UPDATE person SET home_lat = 49.0 WHERE short_name = 'AB'"));
        assertThrows(SQLException.class, () -> TestDatabase.execute(db, "UPDATE person SET comfort_seats = 0 WHERE short_name = 'AB'"));
    }

    @Test
    void v3AddsVersionsAndRolesWithoutTouchingTheData() throws SQLException {
        assertEquals(List.of("0|null", "0|null"), list(
                "SELECT version || '|' || coalesce(home_address, 'null') FROM person ORDER BY id"));
        assertEquals(List.of("admin", "coach", "organizer"), list("SELECT name FROM role ORDER BY name"));
        assertEquals(List.of("ROLES_MANAGE"), list("SELECT permission FROM role_permission rp JOIN role r ON r.id = rp.role "
                + "WHERE r.name = 'admin' AND permission = 'ROLES_MANAGE'"));
        // an address without coordinates, an unknown permission and the same role twice are not possible
        assertThrows(SQLException.class, () -> TestDatabase.execute(db, "UPDATE person SET home_address = 'Nowhere' WHERE id = 1"));
        assertThrows(SQLException.class, () -> TestDatabase.execute(db, "INSERT INTO role_permission VALUES (1, 'EVERYTHING')"));
        TestDatabase.execute(db, "INSERT INTO person_role (person, role) VALUES (1, 1)");
        assertThrows(SQLException.class, () -> TestDatabase.execute(db, "INSERT INTO person_role (person, role) VALUES (1, 1)"));
    }

    @Test
    void migratingAgainChangesNothing() {
        Database.migrate(db);
    }
}
