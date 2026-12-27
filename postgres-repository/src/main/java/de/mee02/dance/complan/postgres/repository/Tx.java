package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.ConflictException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** One repository method = one transaction. */
final class Tx {
    @FunctionalInterface
    interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private Tx() {
    }

    static <T> T write(DataSource dataSource, Work<T> work) {
        return run(dataSource, false, Connection.TRANSACTION_READ_COMMITTED, work);
    }

    static <T> T read(DataSource dataSource, Work<T> work) {
        return run(dataSource, true, Connection.TRANSACTION_REPEATABLE_READ, work);
    }

    /** Reads use one snapshot, so that a concurrent change is seen completely or not at all. */
    private static <T> T run(DataSource dataSource, boolean readOnly, int isolation, Work<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            connection.setReadOnly(readOnly);
            connection.setTransactionIsolation(isolation);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            // 23505: unique violation, 40001: serialization failure: somebody was faster
            if ("23505".equals(e.getSQLState()) || "40001".equals(e.getSQLState())) {
                throw new ConflictException("The data was changed concurrently");
            }
            throw new IllegalStateException("Database error: " + e.getSQLState(), e);
        }
    }
}
