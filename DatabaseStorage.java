package com.kingdom.nametags.utils;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Persistence backend supporting YAML files, SQLite, and MySQL.
 */
public final class DatabaseStorage {

    public enum BackendType {
        YAML,
        SQLITE,
        MYSQL
    }

    private final JavaPlugin plugin;
    private final DebugLogger logger;
    private BackendType backendType = BackendType.SQLITE;
    private File yamlFolder;
    private Connection sqlConnection;
    private String tablePrefix = "knt_";
    private String jdbcUrl;
    private String mysqlUser;
    private String mysqlPassword;

    public DatabaseStorage(JavaPlugin plugin, DebugLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public synchronized void initialize(FileConfiguration config) {
        close();

        String rawType = config.getString("type", "SQLITE").toUpperCase();
        try {
            this.backendType = BackendType.valueOf(rawType);
        } catch (IllegalArgumentException ex) {
            logger.warn("Unknown database type '" + rawType + "', falling back to YAML.");
            this.backendType = BackendType.YAML;
        }

        if (backendType == BackendType.YAML) {
            initYaml(config);
            return;
        }

        try {
            if (backendType == BackendType.SQLITE) {
                initSqlite(config);
            } else {
                initMysql(config);
            }
            createTables();
            logger.info("Initialized " + backendType + " storage backend.");
        } catch (Exception ex) {
            logger.error("Failed to initialize " + backendType + " storage, falling back to YAML", ex);
            this.backendType = BackendType.YAML;
            initYaml(config);
        }
    }

    private void initYaml(FileConfiguration config) {
        String folderName = config.getString("yaml.folder", "players");
        this.yamlFolder = new File(plugin.getDataFolder(), folderName);
        if (!yamlFolder.exists() && !yamlFolder.mkdirs()) {
            logger.warn("Could not create player storage folder: " + yamlFolder.getAbsolutePath());
        }
        logger.info("Initialized YAML player storage at " + folderName + "/");
    }

    private void initSqlite(FileConfiguration config) throws SQLException, ClassNotFoundException {
        Class.forName("org.sqlite.JDBC");
        String fileName = config.getString("sqlite.file", "kingdomnametags.db");
        File dbFile = new File(plugin.getDataFolder(), fileName);
        if (!dbFile.getParentFile().exists()) {
            dbFile.getParentFile().mkdirs();
        }
        this.tablePrefix = "knt_";
        this.jdbcUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        this.sqlConnection = DriverManager.getConnection(this.jdbcUrl);
    }

    private void initMysql(FileConfiguration config) throws SQLException {
        String host = config.getString("mysql.host", "127.0.0.1");
        int port = config.getInt("mysql.port", 3306);
        String database = config.getString("mysql.database", "kingdomnametags");
        this.mysqlUser = config.getString("mysql.username", "root");
        this.mysqlPassword = config.getString("mysql.password", "");
        boolean useSsl = config.getBoolean("mysql.use-ssl", false);
        int timeout = config.getInt("mysql.connection-timeout-ms", 10000);
        this.tablePrefix = sanitizePrefix(config.getString("mysql.table-prefix", "knt_"));

        this.jdbcUrl = "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + useSsl
                + "&connectTimeout=" + timeout
                + "&autoReconnect=true&characterEncoding=utf8";
        this.sqlConnection = DriverManager.getConnection(this.jdbcUrl, this.mysqlUser, this.mysqlPassword);
    }

    private String sanitizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "knt_";
        }
        return prefix.replaceAll("[^a-zA-Z0-9_]", "");
    }

    private void ensureConnection() throws SQLException {
        if (sqlConnection == null || sqlConnection.isClosed()) {
            if (backendType == BackendType.MYSQL) {
                sqlConnection = DriverManager.getConnection(jdbcUrl, mysqlUser, mysqlPassword);
            } else if (backendType == BackendType.SQLITE) {
                sqlConnection = DriverManager.getConnection(jdbcUrl);
            }
        }
    }

    private void createTables() throws SQLException {
        ensureConnection();
        String sql = "CREATE TABLE IF NOT EXISTS " + tablePrefix + "players ("
                + "uuid VARCHAR(36) PRIMARY KEY,"
                + "selected_nametag VARCHAR(64),"
                + "animation_override VARCHAR(64),"
                + "own_visible BOOLEAN NOT NULL DEFAULT 1,"
                + "others_visible BOOLEAN NOT NULL DEFAULT 1,"
                + "belowname_visible BOOLEAN NOT NULL DEFAULT 1,"
                + "unlocked_nametags TEXT"
                + ")";
        try (Statement stmt = sqlConnection.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    public synchronized PlayerSettings load(UUID uuid) {
        PlayerSettings settings = new PlayerSettings(uuid);
        if (backendType == BackendType.YAML) {
            File file = new File(yamlFolder, uuid + ".yml");
            if (!file.exists()) {
                return settings;
            }
            YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
            settings.setSelectedNametagId(data.getString("selected-nametag"));
            settings.setAnimationOverrideId(data.getString("animation-override"));
            settings.setOwnVisible(data.getBoolean("own-visible", true));
            settings.setOthersVisible(data.getBoolean("others-visible", true));
            settings.setBelowNameVisible(data.getBoolean("belowname-visible", true));
            settings.setUnlockedNametags(new HashSet<>(data.getStringList("unlocked-nametags")));
            settings.markClean();
            return settings;
        }

        String query = "SELECT selected_nametag, animation_override, own_visible, others_visible, belowname_visible, unlocked_nametags "
                + "FROM " + tablePrefix + "players WHERE uuid = ?";
        try {
            ensureConnection();
            try (PreparedStatement ps = sqlConnection.prepareStatement(query)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        settings.setSelectedNametagId(rs.getString("selected_nametag"));
                        settings.setAnimationOverrideId(rs.getString("animation_override"));
                        settings.setOwnVisible(rs.getBoolean("own_visible"));
                        settings.setOthersVisible(rs.getBoolean("others_visible"));
                        settings.setBelowNameVisible(rs.getBoolean("belowname_visible"));
                        String rawUnlocked = rs.getString("unlocked_nametags");
                        if (rawUnlocked != null && !rawUnlocked.isBlank()) {
                            settings.setUnlockedNametags(new HashSet<>(Arrays.asList(rawUnlocked.split(","))));
                        }
                    }
                }
            }
        } catch (SQLException ex) {
            logger.error("Failed to load player settings for " + uuid, ex);
        }
        settings.markClean();
        return settings;
    }

    public synchronized void save(PlayerSettings settings) {
        if (settings == null) {
            return;
        }
        if (backendType == BackendType.YAML) {
            File file = new File(yamlFolder, settings.getUniqueId() + ".yml");
            YamlConfiguration data = new YamlConfiguration();
            data.set("selected-nametag", settings.getSelectedNametagId());
            data.set("animation-override", settings.getAnimationOverrideId());
            data.set("own-visible", settings.isOwnVisible());
            data.set("others-visible", settings.isOthersVisible());
            data.set("belowname-visible", settings.isBelowNameVisible());
            data.set("unlocked-nametags", settings.getUnlockedNametags().stream().sorted().toList());
            try {
                data.save(file);
                settings.markClean();
            } catch (IOException ex) {
                logger.error("Failed to save YAML player settings for " + settings.getUniqueId(), ex);
            }
            return;
        }

        Set<String> unlocks = settings.getUnlockedNametags();
        String joinedUnlocks = String.join(",", unlocks);

        String sql = (backendType == BackendType.MYSQL)
                ? "INSERT INTO " + tablePrefix + "players (uuid, selected_nametag, animation_override, own_visible, others_visible, belowname_visible, unlocked_nametags) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                + "selected_nametag=VALUES(selected_nametag), animation_override=VALUES(animation_override), "
                + "own_visible=VALUES(own_visible), others_visible=VALUES(others_visible), "
                + "belowname_visible=VALUES(belowname_visible), unlocked_nametags=VALUES(unlocked_nametags)"
                : "INSERT INTO " + tablePrefix + "players (uuid, selected_nametag, animation_override, own_visible, others_visible, belowname_visible, unlocked_nametags) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET "
                + "selected_nametag=excluded.selected_nametag, animation_override=excluded.animation_override, "
                + "own_visible=excluded.own_visible, others_visible=excluded.others_visible, "
                + "belowname_visible=excluded.belowname_visible, unlocked_nametags=excluded.unlocked_nametags";

        try {
            ensureConnection();
            try (PreparedStatement ps = sqlConnection.prepareStatement(sql)) {
                ps.setString(1, settings.getUniqueId().toString());
                ps.setString(2, settings.getSelectedNametagId());
                ps.setString(3, settings.getAnimationOverrideId());
                ps.setBoolean(4, settings.isOwnVisible());
                ps.setBoolean(5, settings.isOthersVisible());
                ps.setBoolean(6, settings.isBelowNameVisible());
                ps.setString(7, joinedUnlocks);
                ps.executeUpdate();
                settings.markClean();
            }
        } catch (SQLException ex) {
            logger.error("Failed to save player settings for " + settings.getUniqueId(), ex);
        }
    }

    public BackendType getBackendType() {
        return backendType;
    }

    public synchronized void close() {
        if (sqlConnection != null) {
            try {
                if (!sqlConnection.isClosed()) {
                    sqlConnection.close();
                }
            } catch (SQLException ignored) {
                // Closing during reload/shutdown.
            } finally {
                sqlConnection = null;
            }
        }
    }
}
