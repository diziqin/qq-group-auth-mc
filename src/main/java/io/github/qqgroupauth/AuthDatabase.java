package io.github.qqgroupauth;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;

public final class AuthDatabase {
    private final QqGroupAuthPlugin plugin;
    private final File databaseFile;
    private Connection connection;

    public AuthDatabase(QqGroupAuthPlugin plugin) {
        this.plugin = plugin;
        this.databaseFile = new File(plugin.getDataFolder(), "auth.db");
    }

    public void open() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA foreign_keys=ON");
            }
            migrate();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to open SQLite database.", e);
        }
    }

    public void close() {
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
        }
    }

    public File getDatabaseFile() {
        return databaseFile;
    }

    public boolean userExists(String username) {
        return findUser(username).isPresent();
    }

    public Optional<UserRecord> findUser(String username) {
        String sql = "SELECT username,password_hash,status,qq_user_id,qq_group_id,qq_nickname,last_login_at FROM users WHERE username = ? COLLATE NOCASE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new UserRecord(
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("status"),
                        rs.getString("qq_user_id"),
                        rs.getString("qq_group_id"),
                        rs.getString("qq_nickname"),
                        rs.getLong("last_login_at")
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public PendingRecord createOrReplacePending(String username, String passwordHash, String code, long expiresAt) {
        String deleteSql = "DELETE FROM pending_registrations WHERE username = ? COLLATE NOCASE OR code = ?";
        String insertSql = """
                INSERT INTO pending_registrations(username,password_hash,code,status,expires_at,created_at)
                VALUES(?,?,?,?,?,?)
                """;
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement(deleteSql)) {
                delete.setString(1, username);
                delete.setString(2, code);
                delete.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                insert.setString(1, username);
                insert.setString(2, passwordHash);
                insert.setString(3, code);
                insert.setString(4, "PENDING");
                insert.setLong(5, expiresAt);
                insert.setLong(6, Instant.now().getEpochSecond());
                insert.executeUpdate();
            }
            connection.commit();
            return findPendingByCode(code).orElseThrow();
        } catch (SQLException e) {
            rollback();
            throw new IllegalStateException(e);
        } finally {
            setAutoCommit(true);
        }
    }

    public Optional<PendingRecord> findPendingByCode(String code) {
        String sql = "SELECT id,username,password_hash,code,status,expires_at FROM pending_registrations WHERE code = ? AND status = 'PENDING'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new PendingRecord(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("code"),
                        rs.getString("status"),
                        rs.getLong("expires_at")
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public ConfirmResult confirmCode(String code, String qqUserId, String groupId, String nickname, int maxAccountsPerQq) {
        PendingRecord pending = findPendingByCode(code).orElse(null);
        if (pending == null || pending.expiresAt() < Instant.now().getEpochSecond()) {
            expireCode(code);
            return ConfirmResult.invalid();
        }
        if (countAccountsByQq(qqUserId) >= maxAccountsPerQq) {
            return ConfirmResult.bindLimit();
        }
        if (userExists(pending.username())) {
            expireCode(code);
            return ConfirmResult.invalid();
        }
        String userSql = """
                INSERT INTO users(username,password_hash,status,qq_user_id,qq_group_id,qq_nickname,created_at,updated_at,last_login_at)
                VALUES(?,?,?,?,?,?,?,?,?)
                """;
        String pendingSql = "UPDATE pending_registrations SET status='CONSUMED',qq_user_id=?,qq_group_id=?,qq_nickname=?,confirmed_at=? WHERE id=?";
        long now = Instant.now().getEpochSecond();
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement user = connection.prepareStatement(userSql)) {
                user.setString(1, pending.username());
                user.setString(2, pending.passwordHash());
                user.setString(3, "ACTIVE");
                user.setString(4, qqUserId);
                user.setString(5, groupId);
                user.setString(6, emptyToNull(nickname));
                user.setLong(7, now);
                user.setLong(8, now);
                user.setLong(9, 0L);
                user.executeUpdate();
            }
            try (PreparedStatement update = connection.prepareStatement(pendingSql)) {
                update.setString(1, qqUserId);
                update.setString(2, groupId);
                update.setString(3, emptyToNull(nickname));
                update.setLong(4, now);
                update.setLong(5, pending.id());
                update.executeUpdate();
            }
            connection.commit();
            return ConfirmResult.success(pending.username());
        } catch (SQLException e) {
            rollback();
            throw new IllegalStateException(e);
        } finally {
            setAutoCommit(true);
        }
    }

    public void updateLastLogin(String username) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE users SET last_login_at=?,updated_at=? WHERE username=? COLLATE NOCASE")) {
            long now = Instant.now().getEpochSecond();
            ps.setLong(1, now);
            ps.setLong(2, now);
            ps.setString(3, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private int countAccountsByQq(String qqUserId) {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM users WHERE qq_user_id = ?")) {
            ps.setString(1, qqUserId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void expireCode(String code) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE pending_registrations SET status='EXPIRED' WHERE code=? AND status='PENDING'")) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void migrate() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users(
                      username TEXT PRIMARY KEY COLLATE NOCASE,
                      password_hash TEXT NOT NULL,
                      status TEXT NOT NULL,
                      qq_user_id TEXT,
                      qq_group_id TEXT,
                      qq_nickname TEXT,
                      created_at INTEGER NOT NULL,
                      updated_at INTEGER NOT NULL,
                      last_login_at INTEGER NOT NULL DEFAULT 0
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pending_registrations(
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      username TEXT NOT NULL COLLATE NOCASE,
                      password_hash TEXT NOT NULL,
                      code TEXT NOT NULL UNIQUE,
                      status TEXT NOT NULL,
                      expires_at INTEGER NOT NULL,
                      created_at INTEGER NOT NULL,
                      qq_user_id TEXT,
                      qq_group_id TEXT,
                      qq_nickname TEXT,
                      confirmed_at INTEGER
                    )
                    """);
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_users_qq ON users(qq_user_id)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_pending_code ON pending_registrations(code,status)");
        }
    }

    private void rollback() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    private void setAutoCommit(boolean value) {
        try {
            connection.setAutoCommit(value);
        } catch (SQLException ignored) {
        }
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public record UserRecord(String username, String passwordHash, String status, String qqUserId, String qqGroupId, String qqNickname, long lastLoginAt) {
        public boolean active() {
            return "ACTIVE".equalsIgnoreCase(status);
        }
    }

    public record PendingRecord(long id, String username, String passwordHash, String code, String status, long expiresAt) {
    }

    public record ConfirmResult(boolean success, String code, String username) {
        public static ConfirmResult success(String username) {
            return new ConfirmResult(true, "OK", username);
        }

        public static ConfirmResult invalid() {
            return new ConfirmResult(false, "INVALID_CODE", "");
        }

        public static ConfirmResult bindLimit() {
            return new ConfirmResult(false, "BIND_LIMIT", "");
        }
    }
}
