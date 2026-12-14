import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class MemberDao {
    public static final String DEFAULT_DATABASE_NAME = "fitzone1";
    public static final int MAX_NAME_LENGTH = 150;
    public static final int MAX_PHONE_LENGTH = 10;
    public static final int MAX_EMAIL_LENGTH = 150;

    private static final String JDBC_PREFIX = "jdbc:mysql://";
    private static final String SELECT_SQL =
            "SELECT id, name, phone, email, membership, start_date, end_date, active, fees_received FROM members";

    private final String databaseName;
    private final String serverUrl;
    private final String databaseUrl;
    private final String username;
    private final String password;

    public MemberDao() throws SQLException {
        this(System.getenv("MYSQL_URL"), envOrThrow("MYSQL_USER", true), envOrThrow("MYSQL_PASSWORD", false));
    }

    public MemberDao(String configuredUrl, String username, String password) throws SQLException {
        if (username == null || username.trim().isEmpty()) {
            throw new SQLException("MySQL username must not be blank.");
        }
        if (password == null) {
            throw new SQLException("MySQL password must not be null.");
        }
        String url = (configuredUrl == null || configuredUrl.trim().isEmpty())
                ? JDBC_PREFIX + "localhost:3306/" + DEFAULT_DATABASE_NAME + "?serverTimezone=UTC"
                : configuredUrl.trim();
        JdbcParts parts = parseJdbcUrl(url);
        this.databaseName = parts.databaseName;
        this.serverUrl = parts.serverUrl;
        this.databaseUrl = parts.databaseUrl;
        this.username = username.trim();
        this.password = password;
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public void initializeSchema() throws SQLException {
        try (Connection c = DriverManager.getConnection(serverUrl, username, password);
             Statement s = c.createStatement()) {
            s.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + databaseName + "`");
        }
        String tableSql = "CREATE TABLE IF NOT EXISTS members ("
                + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                + "name VARCHAR(" + MAX_NAME_LENGTH + ") NOT NULL, "
                + "phone VARCHAR(" + MAX_PHONE_LENGTH + ") NOT NULL, "
                + "email VARCHAR(" + MAX_EMAIL_LENGTH + ") NOT NULL, "
                + "membership VARCHAR(50) NOT NULL, "
                + "start_date DATE NOT NULL, "
                + "end_date DATE NOT NULL, "
                + "active TINYINT(1) NOT NULL DEFAULT 1, "
                + "fees_received DECIMAL(15, 2) NOT NULL DEFAULT 0.00)";
        try (Connection c = getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate(tableSql);
        }
    }

    public long addMember(String name, String phone, String email, String plan,
                          LocalDate startDate, Member.Status status,
                          BigDecimal feesReceived, LocalDate validUntil) throws SQLException {
        String sql = "INSERT INTO members (name, phone, email, membership, start_date, end_date, active, fees_received) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, phone);
            ps.setString(3, email);
            ps.setString(4, plan);
            ps.setDate(5, Date.valueOf(startDate));
            ps.setDate(6, Date.valueOf(validUntil));
            ps.setBoolean(7, status == Member.Status.ACTIVE);
            ps.setBigDecimal(8, feesReceived);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
                throw new SQLException("MySQL did not return an ID for the new member.");
            }
        }
    }

    public List<Member> findAll() throws SQLException {
        List<Member> members = new ArrayList<>();
        try (Connection c = getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(SELECT_SQL + " ORDER BY id")) {
            while (rs.next()) members.add(readMember(rs));
        }
        return members;
    }

    public Optional<Member> findById(long id) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_SQL + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(readMember(rs)) : Optional.empty();
            }
        }
    }

    public List<Member> search(String keyword) throws SQLException {
        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        String sql = SELECT_SQL + " WHERE LOWER(name) LIKE ? ESCAPE '\\\\'"
                + " OR LOWER(phone) LIKE ? ESCAPE '\\\\'"
                + " OR LOWER(email) LIKE ? ESCAPE '\\\\' ORDER BY id";
        List<Member> members = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) members.add(readMember(rs));
            }
        }
        return members;
    }

    public boolean updateStatus(long id, Member.Status status) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE members SET active = ? WHERE id = ?")) {
            ps.setBoolean(1, status == Member.Status.ACTIVE);
            ps.setLong(2, id);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean removeMember(long id) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM members WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(databaseUrl, username, password);
    }

    private static Member readMember(ResultSet rs) throws SQLException {
        Date start = rs.getDate("start_date");
        Date end = rs.getDate("end_date");
        BigDecimal fees = rs.getBigDecimal("fees_received");
        return new Member(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("membership"),
                start != null ? start.toLocalDate() : null,
                rs.getBoolean("active") ? Member.Status.ACTIVE : Member.Status.INACTIVE,
                fees != null ? fees : BigDecimal.ZERO,
                end != null ? end.toLocalDate() : null);
    }

    private static String envOrThrow(String name, boolean requireNonBlank) throws SQLException {
        String value = System.getenv(name);
        if (value == null || (requireNonBlank && value.trim().isEmpty())) {
            throw new SQLException("Environment variable " + name + " is not set.");
        }
        return value;
    }

    static JdbcParts parseJdbcUrl(String jdbcUrl) throws SQLException {
        if (jdbcUrl == null || !jdbcUrl.startsWith(JDBC_PREFIX)) {
            throw new SQLException("MYSQL_URL must start with " + JDBC_PREFIX);
        }
        String rest = jdbcUrl.substring(JDBC_PREFIX.length());
        int q = rest.indexOf('?');
        String main = q < 0 ? rest : rest.substring(0, q);
        String query = q < 0 ? "" : rest.substring(q);
        int slash = main.indexOf('/');
        String host = slash < 0 ? main : main.substring(0, slash);
        String db = slash < 0 ? DEFAULT_DATABASE_NAME : main.substring(slash + 1).trim();
        if (db.isEmpty()) db = DEFAULT_DATABASE_NAME;
        if (host.isEmpty()) throw new SQLException("MYSQL_URL must include a MySQL host.");
        if (!db.matches("[A-Za-z0-9_$\\-]+")) throw new SQLException("Invalid MySQL database name: " + db);
        return new JdbcParts(db, JDBC_PREFIX + host + "/" + query, JDBC_PREFIX + host + "/" + db + query);
    }

    static final class JdbcParts {
        final String databaseName;
        final String serverUrl;
        final String databaseUrl;

        JdbcParts(String databaseName, String serverUrl, String databaseUrl) {
            this.databaseName = databaseName;
            this.serverUrl = serverUrl;
            this.databaseUrl = databaseUrl;
        }
    }
}
