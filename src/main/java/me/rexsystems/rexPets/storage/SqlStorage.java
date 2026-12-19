package me.rexsystems.rexPets.storage;

import me.rexsystems.rexPets.pet.PetInstance;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * SQLite or MySQL through JDBC. Both drivers ship with Paper. One connection, used from the
 * storage thread only, reopened when it drops.
 */
public final class SqlStorage implements PetStorage {

    private final boolean mysql;
    private final String url;
    private final Properties properties = new Properties();
    private final String pets;
    private final String players;
    private final Logger logger;
    private Connection connection;

    private SqlStorage(boolean mysql, String url, String prefix, Logger logger) {
        this.mysql = mysql;
        this.url = url;
        this.pets = prefix + "pets";
        this.players = prefix + "players";
        this.logger = logger;
    }

    public static SqlStorage sqlite(File file, String prefix, Logger logger) {
        return new SqlStorage(false, "jdbc:sqlite:" + file.getAbsolutePath(), prefix, logger);
    }

    public static SqlStorage mysql(String host, int port, String database, String user, String password, boolean ssl,
                                   String prefix, Logger logger) {
        String url = "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + ssl + "&allowPublicKeyRetrieval=true&characterEncoding=utf8&useUnicode=true";
        SqlStorage storage = new SqlStorage(true, url, prefix, logger);
        storage.properties.setProperty("user", user == null ? "" : user);
        storage.properties.setProperty("password", password == null ? "" : password);
        return storage;
    }

    @Override
    public synchronized void open() throws Exception {
        try {
            Class.forName(mysql ? "com.mysql.cj.jdbc.Driver" : "org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            if (mysql) {
                Class.forName("com.mysql.jdbc.Driver");
            } else {
                throw ex;
            }
        }
        Connection c = connection();
        try (Statement st = c.createStatement()) {
            String text = mysql ? "VARCHAR(255) CHARACTER SET utf8mb4" : "TEXT";
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + pets + " ("
                    + "id VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + "owner VARCHAR(36) NOT NULL,"
                    + "type VARCHAR(64) NOT NULL,"
                    + "rarity VARCHAR(32) NOT NULL,"
                    + "level INT NOT NULL,"
                    + "xp DOUBLE NOT NULL,"
                    + "name " + text + " NULL,"
                    + "active INT NOT NULL,"
                    + "created BIGINT NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + players + " ("
                    + "uuid VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + "name VARCHAR(16) NULL,"
                    + "hide_others INT NOT NULL)");
            try {
                st.executeUpdate(mysql
                        ? "CREATE INDEX " + pets + "_owner ON " + pets + " (owner)"
                        : "CREATE INDEX IF NOT EXISTS " + pets + "_owner ON " + pets + " (owner)");
            } catch (SQLException ignored) {
                // MySQL has no IF NOT EXISTS for indexes; it fails once the index is there.
            }
        }
    }

    private Connection connection() throws SQLException {
        if (connection != null) {
            try {
                if (!connection.isClosed() && connection.isValid(2)) {
                    return connection;
                }
            } catch (SQLException ignored) {
            }
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
        }
        connection = mysql ? DriverManager.getConnection(url, properties) : DriverManager.getConnection(url);
        if (!mysql) {
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
            }
        }
        return connection;
    }

    @Override
    public synchronized Record load(UUID owner) throws Exception {
        Connection c = connection();
        List<PetInstance> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, type, rarity, level, xp, name, active, created FROM " + pets + " WHERE owner = ? ORDER BY created")) {
            ps.setString(1, owner.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID id;
                    try {
                        id = UUID.fromString(rs.getString("id"));
                    } catch (IllegalArgumentException ex) {
                        continue;
                    }
                    list.add(new PetInstance(id, rs.getString("type"), rs.getString("rarity"), rs.getInt("level"),
                            rs.getDouble("xp"), rs.getString("name"), rs.getInt("active") != 0, rs.getLong("created")));
                }
            }
        }
        boolean hide = false;
        try (PreparedStatement ps = c.prepareStatement("SELECT hide_others FROM " + players + " WHERE uuid = ?")) {
            ps.setString(1, owner.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    hide = rs.getInt(1) != 0;
                }
            }
        }
        return new Record(list, hide);
    }

    @Override
    public synchronized void save(UUID owner, String name, List<PetInstance> list, boolean hideOthers) throws Exception {
        Connection c = connection();
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM " + pets + " WHERE owner = ?")) {
                del.setString(1, owner.toString());
                del.executeUpdate();
            }
            try (PreparedStatement ins = c.prepareStatement("INSERT INTO " + pets
                    + " (id, owner, type, rarity, level, xp, name, active, created) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                for (PetInstance pet : list) {
                    ins.setString(1, pet.id().toString());
                    ins.setString(2, owner.toString());
                    ins.setString(3, pet.type());
                    ins.setString(4, pet.rarity());
                    ins.setInt(5, pet.level());
                    ins.setDouble(6, pet.xp());
                    ins.setString(7, pet.customName());
                    ins.setInt(8, pet.active() ? 1 : 0);
                    ins.setLong(9, pet.created());
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            try (PreparedStatement up = c.prepareStatement("REPLACE INTO " + players + " (uuid, name, hide_others) VALUES (?, ?, ?)")) {
                up.setString(1, owner.toString());
                up.setString(2, name == null ? null : name.length() > 16 ? name.substring(0, 16) : name);
                up.setInt(3, hideOthers ? 1 : 0);
                up.executeUpdate();
            }
            c.commit();
        } catch (Exception ex) {
            try {
                c.rollback();
            } catch (SQLException rollback) {
                logger.warning("Rollback failed: " + rollback.getMessage());
            }
            throw ex;
        } finally {
            try {
                c.setAutoCommit(auto);
            } catch (SQLException ignored) {
            }
        }
    }

    @Override
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }

    @Override
    public String type() {
        return mysql ? "MySQL" : "SQLite";
    }
}
