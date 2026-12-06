package com.aurelia.hallbooking.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Repairs legacy or partially migrated MySQL tables before Hibernate's ddl-auto=update runs,
 * while preserving existing booking rows in marriage_hall_bookings.
 */
@Component
public class LegacySchemaRepairPostProcessor implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(LegacySchemaRepairPostProcessor.class);
    private final AtomicBoolean repaired = new AtomicBoolean(false);

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource dataSource && repaired.compareAndSet(false, true)) {
            repairLegacyMySqlSchema(dataSource);
        }
        return bean;
    }

    private void repairLegacyMySqlSchema(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            if (product == null || !product.toLowerCase().contains("mysql")) {
                return;
            }

            repairHallsTable(conn);
            dropLegacyCheckConstraints(conn, "marriage_hall_bookings");
        } catch (Exception ex) {
            log.warn("Legacy schema pre-check skipped or encountered warning: {}", ex.getMessage());
        }
    }

    private void repairHallsTable(Connection conn) throws Exception {
        String hallsTable = findTableNameIgnoreCase(conn, "halls");
        if (hallsTable == null) {
            return;
        }

        boolean hasIdColumn = false;
        boolean hasSlugColumn = false;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COLUMN_NAME FROM information_schema.columns " +
                "WHERE table_schema = DATABASE() AND table_name = ?")) {
            ps.setString(1, hallsTable);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String col = rs.getString(1);
                    if ("id".equalsIgnoreCase(col)) {
                        hasIdColumn = true;
                    } else if ("slug".equalsIgnoreCase(col)) {
                        hasSlugColumn = true;
                    }
                }
            }
        }

        if (!hasIdColumn || !hasSlugColumn) {
            log.info("Detected incompatible legacy '{}' table without 'id'/'slug' columns. Recreating cleanly for pavilion seeding.", hallsTable);
            try (Statement st = conn.createStatement()) {
                st.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    st.execute("DROP TABLE IF EXISTS `" + escapeIdentifier(hallsTable) + "`");
                } finally {
                    st.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return;
        }

        try (Statement st = conn.createStatement()) {
            String quoted = "`" + escapeIdentifier(hallsTable) + "`";
            st.executeUpdate(
                    "UPDATE " + quoted + " SET image_url = '/images/hall_royal_darbar_1796103473274.jpg' " +
                    "WHERE image_url IS NULL OR image_url = '' OR CHAR_LENGTH(image_url) > 512");
            st.executeUpdate(
                    "UPDATE " + quoted + " SET description = 'Curated Aurelia Pavilions wedding venue.' " +
                    "WHERE description IS NULL OR description = '' OR CHAR_LENGTH(description) > 1000");
        }
    }

    private void dropLegacyCheckConstraints(Connection conn, String targetName) throws Exception {
        String actualTable = findTableNameIgnoreCase(conn, targetName);
        if (actualTable == null) {
            return;
        }

        List<String> checkNames = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT CONSTRAINT_NAME FROM information_schema.table_constraints " +
                "WHERE table_schema = DATABASE() AND table_name = ? AND CONSTRAINT_TYPE = 'CHECK'")) {
            ps.setString(1, actualTable);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    checkNames.add(rs.getString(1));
                }
            }
        }

        if (!checkNames.isEmpty()) {
            String quotedTable = "`" + escapeIdentifier(actualTable) + "`";
            try (Statement st = conn.createStatement()) {
                for (String checkName : checkNames) {
                    log.info("Dropping legacy CHECK constraint '{}' on '{}'", checkName, actualTable);
                    st.execute("ALTER TABLE " + quotedTable + " DROP CHECK `" + escapeIdentifier(checkName) + "`");
                }
            }
        }
    }

    private String findTableNameIgnoreCase(Connection conn, String expectedName) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT table_name FROM information_schema.tables " +
                "WHERE table_schema = DATABASE() AND LOWER(table_name) = LOWER(?) LIMIT 1")) {
            ps.setString(1, expectedName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
            }
        }
        return null;
    }

    private String escapeIdentifier(String identifier) {
        return identifier.replace("`", "");
    }
}
