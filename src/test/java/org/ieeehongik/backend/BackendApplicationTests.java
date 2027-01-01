package org.ieeehongik.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@DirtiesContext
class BackendApplicationTests {

  @Container @ServiceConnection static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

  @Test
  void contextLoads() {}

  @Test
  void migratesEmptyDatabaseOnce(@Autowired Flyway flyway, @Autowired JdbcTemplate jdbc) {
    assertThat(jdbc.queryForList("SHOW TABLES", String.class))
        .contains(
            "flyway_schema_history",
            "account",
            "semester",
            "semester_config",
            "semester_membership",
            "participation_restriction",
            "automatic_job_failure")
        .doesNotContain("job_failure_test_work");
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1",
                Integer.class))
        .isEqualTo(1);
  }

  @Test
  void verifiesUniqueKeysAndForeignKeys(@Autowired JdbcTemplate jdbc) {
    assertThat(
            jdbc.queryForList(
                """
                SELECT CONCAT(table_name, ':', GROUP_CONCAT(column_name ORDER BY seq_in_index))
                FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND non_unique = 0 AND index_name <> 'PRIMARY'
                  AND table_name IN ('account', 'semester', 'semester_membership')
                GROUP BY table_name, index_name
                """,
                String.class))
        .containsExactlyInAnyOrder(
            "account:email",
            "account:student_number",
            "semester:year,term",
            "semester_membership:account_id,semester_id");

    assertThat(
            jdbc.queryForList(
                """
                SELECT CONCAT(k.table_name, '.', k.column_name, '->',
                              k.referenced_table_name, '.', k.referenced_column_name, ':', r.delete_rule)
                FROM information_schema.key_column_usage k
                JOIN information_schema.referential_constraints r
                  USING (constraint_schema, table_name, constraint_name)
                WHERE k.table_schema = DATABASE()
                  AND k.table_name IN ('semester_config', 'semester_membership', 'participation_restriction')
                """,
                String.class))
        .containsExactlyInAnyOrder(
            "semester_config.current_semester_id->semester.id:RESTRICT",
            "semester_membership.account_id->account.id:RESTRICT",
            "semester_membership.semester_id->semester.id:RESTRICT",
            "participation_restriction.account_id->account.id:RESTRICT");
  }

  @Test
  void verifiesColumnTypesAndJobFailureSchema(@Autowired JdbcTemplate jdbc) {
    var columns =
        jdbc.queryForList(
            """
            SELECT CONCAT(table_name, '.', column_name, ':', column_type, ':', is_nullable, IF(column_key = 'PRI', ':PRI', ''))
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
            """,
            String.class);
    assertThat(columns)
        .contains(
            "account.role:varchar(20):NO",
            "semester.term:varchar(20):NO",
            "semester_membership.status:varchar(20):NO",
            "participation_restriction.scope:varchar(20):NO",
            "participation_restriction.source:varchar(30):NO",
            "participation_restriction.status:varchar(20):NO",
            "account.created_at:datetime(6):NO",
            "account.updated_at:datetime(6):NO",
            "semester_membership.created_at:datetime(6):NO",
            "semester_membership.updated_at:datetime(6):NO",
            "participation_restriction.start_at:datetime(6):NO",
            "participation_restriction.end_at:datetime(6):NO",
            "participation_restriction.cancelled_at:datetime(6):YES",
            "participation_restriction.created_at:datetime(6):NO",
            "participation_restriction.updated_at:datetime(6):NO");
    assertThat(columns)
        .filteredOn(column -> column.startsWith("automatic_job_failure."))
        .containsExactlyInAnyOrder(
            "automatic_job_failure.id:varchar(36):NO:PRI",
            "automatic_job_failure.job_type:varchar(80):NO",
            "automatic_job_failure.target_type:varchar(80):YES",
            "automatic_job_failure.target_id:bigint:YES",
            "automatic_job_failure.failed_at_utc:datetime(6):NO",
            "automatic_job_failure.error_type:varchar(255):NO",
            "automatic_job_failure.error_summary:varchar(255):NO");
  }
}
