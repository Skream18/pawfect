package hk.pawfect.auth.otp;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The start-up fix that removes the first version's database rules. Uses mock JDBC objects, because the tests'
 * H2 database is not PostgreSQL and has no such rules.
 */
class LegacyOtpSchemaCleanupTest {

    private static final String DROP_STATUS =
            "alter table auth_otp_challenges drop constraint if exists auth_otp_challenges_status_check";
    private static final String DROP_PURPOSE =
            "alter table auth_otp_challenges drop constraint if exists auth_otp_challenges_purpose_check";

    @Test
    void dropsBothOldRulesOnPostgres() throws Exception {
        Connection connection = connectionTo("PostgreSQL");
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet rows = mock(ResultSet.class);
        ResultSetMetaData columns = mock(ResultSetMetaData.class);
        Statement statement = mock(Statement.class);
        when(connection.prepareStatement(anyString())).thenReturn(query);
        when(query.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false, true, false);
        when(rows.getMetaData()).thenReturn(columns);
        when(columns.getColumnCount()).thenReturn(1);
        when(rows.getInt(1)).thenReturn(1);
        when(connection.createStatement()).thenReturn(statement);

        new LegacyOtpSchemaCleanup(dataSource(connection)).run(null);

        verify(statement).execute(DROP_STATUS);
        verify(statement).execute(DROP_PURPOSE);
    }

    @Test
    void leavesAnUpToDatePostgresDatabaseAlone() throws Exception {
        Connection connection = connectionTo("PostgreSQL");
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet rows = mock(ResultSet.class);
        ResultSetMetaData columns = mock(ResultSetMetaData.class);
        when(connection.prepareStatement(anyString())).thenReturn(query);
        when(query.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false, true, false);
        when(rows.getMetaData()).thenReturn(columns);
        when(columns.getColumnCount()).thenReturn(1);
        when(rows.getInt(1)).thenReturn(0);

        new LegacyOtpSchemaCleanup(dataSource(connection)).run(null);

        verify(connection, never()).createStatement();
    }

    @Test
    void doesNothingOnOtherDatabases() throws Exception {
        Connection connection = connectionTo("H2");

        new LegacyOtpSchemaCleanup(dataSource(connection)).run(null);

        verify(connection, never()).prepareStatement(anyString());
        verify(connection, never()).createStatement();
    }

    @Test
    void anUnreachableDatabaseDoesNotStopStartUp() throws Exception {
        DataSource unreachable = mock(DataSource.class);
        when(unreachable.getConnection()).thenThrow(new SQLException("connection refused"));

        assertThatCode(() -> new LegacyOtpSchemaCleanup(unreachable).run(null)).doesNotThrowAnyException();
    }

    private static Connection connectionTo(String product) throws SQLException {
        Connection connection = mock(Connection.class);
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getDatabaseProductName()).thenReturn(product);
        return connection;
    }

    private static DataSource dataSource(Connection connection) throws SQLException {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        return dataSource;
    }
}
