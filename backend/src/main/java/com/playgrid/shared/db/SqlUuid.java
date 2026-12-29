package com.playgrid.shared.db;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Null-safe UUID readers for MySQL CHAR(36) columns in JdbcTemplate RowMappers. */
public final class SqlUuid {
    private SqlUuid() {}

    public static UUID get(ResultSet rs, String columnLabel) throws SQLException {
        return from(rs.getObject(columnLabel));
    }

    public static UUID get(ResultSet rs, int columnIndex) throws SQLException {
        return from(rs.getObject(columnIndex));
    }

    public static UUID from(Object value) {
        if (value == null) return null;
        if (value instanceof UUID u) return u;
        String s = value.toString().trim();
        return s.isEmpty() ? null : UUID.fromString(s);
    }
}
