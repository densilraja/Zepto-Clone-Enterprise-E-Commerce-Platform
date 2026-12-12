package com.zepto.support;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** Empties every application table between integration tests. */
public final class DatabaseCleaner {

  private DatabaseCleaner() {}

  /**
   * Truncates all tables except Flyway's history.
   *
   * @param jdbc JDBC template of the test context
   */
  public static void clean(JdbcTemplate jdbc) {
    List<String> tables =
        jdbc.queryForList(
            "select table_name from information_schema.tables where table_schema = database()"
                + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'",
            String.class);
    jdbc.execute("SET FOREIGN_KEY_CHECKS = 0");
    try {
      tables.forEach(t -> jdbc.execute("TRUNCATE TABLE `" + t + "`"));
    } finally {
      jdbc.execute("SET FOREIGN_KEY_CHECKS = 1");
    }
  }
}
