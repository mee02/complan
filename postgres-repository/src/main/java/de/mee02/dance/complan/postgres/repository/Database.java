package de.mee02.dance.complan.postgres.repository;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.mee02.dance.complan.common.ConfigurationProvider;
import org.flywaydb.core.Flyway;

import javax.sql.DataSource;
import java.util.ServiceLoader;

/**
 * Connection settings and schema migrations. The connection is configured through the {@link ConfigurationProvider},
 * then a system property of the same name, then an environment variable:
 * <ul>
 *   <li>{@link #URL_KEY} / {@code COMPLAN_DB_URL}, default {@link #DEFAULT_URL}</li>
 *   <li>{@link #USER_KEY} / {@code COMPLAN_DB_USER}, required</li>
 *   <li>{@link #PASSWORD_KEY} / {@code COMPLAN_DB_PASSWORD}, required; never put it in the code or a file in the repository</li>
 * </ul>
 */
public final class Database {
    public static final String URL_KEY = "de.mee02.dance.complan.postgres.repository.url";
    public static final String USER_KEY = "de.mee02.dance.complan.postgres.repository.user";
    public static final String PASSWORD_KEY = "de.mee02.dance.complan.postgres.repository.password";
    public static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/complan";

    private static final String MIGRATIONS = "classpath:db/migration";

    private Database() {
    }

    /** A connection pool configured as described in the class comment; the caller closes it. */
    public static HikariDataSource dataSource() {
        ConfigurationProvider configuration = ServiceLoader.load(ConfigurationProvider.class).findFirst().orElse(null);
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(setting(configuration, URL_KEY, "COMPLAN_DB_URL", DEFAULT_URL));
        config.setUsername(setting(configuration, USER_KEY, "COMPLAN_DB_USER", null));
        config.setPassword(setting(configuration, PASSWORD_KEY, "COMPLAN_DB_PASSWORD", null));
        return new HikariDataSource(config);
    }

    /** Brings the schema up to date; the web application calls this at start-up. */
    public static void migrate(DataSource dataSource) {
        flyway(dataSource, null).migrate();
    }

    /** Migrates up to and including this version (for tests of single migrations). */
    public static void migrate(DataSource dataSource, String targetVersion) {
        flyway(dataSource, targetVersion).migrate();
    }

    /**
     * For a database that was set up by hand with the scripts up to {@code version} (e.g. "2") and has no migration
     * history yet: marks it as being at that version, once. Later migrations then run as usual.
     */
    public static void baseline(DataSource dataSource, String version) {
        Flyway.configure().dataSource(dataSource).locations(MIGRATIONS).baselineVersion(version).load().baseline();
    }

    private static Flyway flyway(DataSource dataSource, String target) {
        var configuration = Flyway.configure().dataSource(dataSource).locations(MIGRATIONS);
        if (target != null) configuration.target(target);
        return configuration.load();
    }

    private static String setting(ConfigurationProvider configuration, String key, String environment, String fallback) {
        String value = configuration == null ? null : configuration.get(key);
        if (value == null) value = System.getProperty(key);
        if (value == null) value = System.getenv(environment);
        if (value != null) return value;
        if (fallback == null) {
            throw new IllegalStateException("Database setting missing: " + key + " (or the environment variable " + environment + ")");
        }
        return fallback;
    }
}
