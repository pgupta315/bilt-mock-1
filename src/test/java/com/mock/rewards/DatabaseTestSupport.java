package com.mock.rewards;

import javax.sql.DataSource;
import java.sql.SQLException;

final class DatabaseTestSupport {
    static void reset(DataSource ds) throws SQLException {
        try (var c = ds.getConnection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM rewards");
            s.executeUpdate("DELETE FROM transactions");
        }
    }
}
