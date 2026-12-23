package org.ieeehongik.backend;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.flywaydb.core.api.CoreErrorCode;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers
class FlywayMigrationFailureTest {

  // Each case owns an empty database, including the migration history it creates.
  @Container final MySQLContainer mysql = new MySQLContainer("mysql:8.4");

  @Test
  void rejectsNonEmptySchemaWithoutHistory() {
    var jdbc = new JdbcTemplate(dataSource());
    jdbc.execute("CREATE TABLE legacy_table (id BIGINT PRIMARY KEY)");

    runner()
        .run(
            context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                  .rootCause()
                  .isInstanceOfSatisfying(
                      FlywayException.class,
                      failure ->
                          assertThat(failure.getErrorCode())
                              .isEqualTo(
                                  CoreErrorCode.NON_EMPTY_SCHEMA_WITHOUT_SCHEMA_HISTORY_TABLE));
            });
    assertThat(jdbc.query("SHOW TABLES", (row, index) -> row.getString(1)))
        .containsExactly("legacy_table");
  }

  @Test
  void rejectsChecksumMismatchOnRestart() {
    runner().run(context -> assertThat(context).hasNotFailed());
    var jdbc = new JdbcTemplate(dataSource());
    // Change only the disposable container's history, never the migration resource.
    assertThat(
            jdbc.update(
                """
                UPDATE flyway_schema_history
                SET checksum = CASE WHEN checksum = 0 THEN 1 ELSE 0 END
                WHERE version = '1'
                """))
        .isEqualTo(1);

    runner()
        .run(
            context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                  .rootCause()
                  .isInstanceOf(FlywayValidateException.class)
                  .hasMessageContaining("checksum mismatch for migration version 1");
            });
  }

  private ApplicationContextRunner runner() {
    return new ApplicationContextRunner()
        .withInitializer(new ConfigDataApplicationContextInitializer())
        .withPropertyValues("spring.profiles.active=test")
        .withBean(DataSource.class, this::dataSource)
        .withConfiguration(AutoConfigurations.of(FlywayAutoConfiguration.class));
  }

  private DataSource dataSource() {
    return new DriverManagerDataSource(
        mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
  }
}
