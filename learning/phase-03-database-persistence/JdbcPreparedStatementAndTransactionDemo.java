import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Learning Objective: JDBC Connection, PreparedStatement, ResultSet, try-with-resources,
 * and explicit transaction rollback against PostgreSQL.
 *
 * Execution (from C:\CAMPUS MANAGEMENT):
 *   java -cp "backend\target\dependency\*;." learning\phase-03-database-persistence\JdbcPreparedStatementAndTransactionDemo.java
 *   (Or run via Maven exec / test classpath with PostgreSQL JDBC driver)
 *
 * SmartCampus Connection: Demonstrates how HikariCP + JdbcTemplate work under the hood
 * without ever concatenating untrusted strings into SQL.
 */
public class JdbcPreparedStatementAndTransactionDemo {

    public static void main(String[] args) {
        String host = System.getenv().getOrDefault("POSTGRES_HOST", "localhost");
        String port = System.getenv().getOrDefault("POSTGRES_PORT", "5432");
        String db = System.getenv().getOrDefault("POSTGRES_DB", "smartcampus");
        String user = System.getenv().getOrDefault("POSTGRES_USER", "smartcampus_app");
        String pass = System.getenv().getOrDefault("POSTGRES_PASSWORD", "smartcampus_dev_only");
        String url = "jdbc:postgresql://" + host + ":" + port + "/" + db;

        try (Connection conn = DriverManager.getConnection(url, user, pass)) {
            conn.setAutoCommit(false);

            // 1. Parameterized SELECT on Flyway metadata
            String selectSql = "SELECT meta_key, meta_value FROM system_metadata WHERE meta_key = ?";
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setString(1, "schema.phase");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        System.out.println("Metadata: " + rs.getString("meta_key") + " = " + rs.getString("meta_value"));
                    }
                }
            }

            // 2. Safe transaction rollback demonstration (leaves DB unmodified)
            String insertDept = "INSERT INTO departments (id, department_code, department_name, active) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertDept)) {
                ps.setObject(1, UUID.randomUUID());
                ps.setString(2, "JDBC99");
                ps.setString(3, "Temporary Rollback Demo Dept");
                ps.setBoolean(4, true);
                ps.executeUpdate();
                System.out.println("Inserted temporary row inside transaction, rolling back now...");
            }
            conn.rollback();
            System.out.println("Transaction rolled back cleanly; dev database remains unmodified.");
        } catch (SQLException ex) {
            System.err.println("JDBC error: " + ex.getMessage());
        }
    }
}
