package com.gestaofinanceira.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Utilitários internos para mapeamento seguro de tipos JDBC e geração de chaves.
 */
public final class JdbcHelper {

    private JdbcHelper() {
    }

    public static Long extrairIdGerado(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (rs.next()) {
                long id = rs.getLong(1);
                if (!rs.wasNull() && id > 0) return id;
            }
            throw new DaoException("Não foi possível obter o ID gerado pelo AUTO_INCREMENT.");
        }
    }

    static Long getNullableLong(ResultSet rs, String col) throws SQLException {
        long val = rs.getLong(col);
        return rs.wasNull() ? null : val;
    }

    static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    static void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime() : null;
    }

    static Timestamp toTimestamp(LocalDateTime ldt) {
        return ldt != null ? Timestamp.valueOf(ldt) : null;
    }

    static LocalDate toLocalDate(Date date) {
        return date != null ? date.toLocalDate() : null;
    }

    static Date toDate(LocalDate ld) {
        return ld != null ? Date.valueOf(ld) : null;
    }
}
