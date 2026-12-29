package com.playgrid.shared.db;

import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SingleColumnRowMapper;

/**
 * Primary JdbcTemplate configured for MySQL CHAR(36) UUID interoperability:
 * - Converts java.util.UUID query/update arguments to canonical 36-char strings before binding.
 * - Maps single-column UUID.class queries from MySQL VARCHAR/CHAR strings back to java.util.UUID.
 */
@Configuration
public class DatabaseConfig {

    @Bean
    @Primary
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource) {
            @Override
            protected PreparedStatementSetter newArgPreparedStatementSetter(Object[] args) {
                return super.newArgPreparedStatementSetter(normalizeUuids(args));
            }

            @Override
            protected PreparedStatementSetter newArgTypePreparedStatementSetter(Object[] args, int[] argTypes) {
                return super.newArgTypePreparedStatementSetter(normalizeUuids(args), argTypes);
            }

            @Override
            @SuppressWarnings("unchecked")
            protected <T> RowMapper<T> getSingleColumnRowMapper(Class<T> requiredType) {
                if (requiredType == UUID.class) {
                    RowMapper<UUID> uuidMapper = (rs, rowNum) -> SqlUuid.get(rs, 1);
                    return (RowMapper<T>) uuidMapper;
                }
                return new SingleColumnRowMapper<>(requiredType);
            }

            private Object[] normalizeUuids(Object[] args) {
                if (args == null || args.length == 0) return args;
                Object[] copy = null;
                for (int i = 0; i < args.length; i++) {
                    if (args[i] instanceof UUID u) {
                        if (copy == null) {
                            copy = args.clone();
                        }
                        copy[i] = u.toString();
                    }
                }
                return copy != null ? copy : args;
            }
        };
    }
}
