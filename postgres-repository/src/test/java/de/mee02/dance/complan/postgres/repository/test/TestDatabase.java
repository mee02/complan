package de.mee02.dance.complan.postgres.repository.test;

import de.mee02.dance.complan.postgres.repository.Database;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * One Postgres container for all tests of the module. Every test gets its own database: empty, or a copy of a database
 * that is migrated and filled with invented data (copying a template takes milliseconds).
 */
final class TestDatabase {
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static PostgreSQLContainer container;
    private static boolean templateReady;

    private TestDatabase() {
    }

    private static synchronized void start() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not available");
        if (container == null) {
            container = new PostgreSQLContainer("postgres:18");
            container.start();   // the container is removed by Testcontainers when the JVM ends
        }
    }

    private static DataSource connect(String database) {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setUrl("jdbc:postgresql://%s:%d/%s".formatted(container.getHost(), container.getMappedPort(5432), database));
        ds.setUser(container.getUsername());
        ds.setPassword(container.getPassword());
        return ds;
    }

    private static void admin(String sql) throws SQLException {
        try (Connection c = connect(container.getDatabaseName()).getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    /** An empty database; the tests are skipped if there is no Docker. */
    static synchronized DataSource create() throws SQLException {
        start();
        String name = "t" + COUNTER.incrementAndGet();
        admin("CREATE DATABASE " + name);
        return connect(name);
    }

    /** A database with all migrations applied and the data of {@code /seed.sql}. */
    static synchronized DataSource seeded() throws Exception {
        start();
        if (!templateReady) {
            admin("CREATE DATABASE template_seeded");
            DataSource template = connect("template_seeded");
            Database.migrate(template);
            execute(template, new String(TestDatabase.class.getResourceAsStream("/seed.sql").readAllBytes()));
            templateReady = true;
        }
        String name = "t" + COUNTER.incrementAndGet();
        admin("CREATE DATABASE " + name + " TEMPLATE template_seeded");
        return connect(name);
    }

    /** Runs SQL in one transaction. */
    static void execute(DataSource source, String sql) throws SQLException {
        try (Connection connection = source.getConnection(); Statement st = connection.createStatement()) {
            connection.setAutoCommit(false);
            st.execute(sql);
            connection.commit();
        }
    }
}
