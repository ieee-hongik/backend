package org.ieeehongik.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class FlywayProfileTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer());

  @Test
  void developmentUsesOnlyFlywayForSchemaCreation() {
    runner
        .withPropertyValues("spring.profiles.active=development")
        .run(
            context -> {
              var environment = context.getEnvironment();
              assertThat(environment.getProperty("spring.flyway.enabled")).isEqualTo("true");
              assertThat(environment.getProperty("spring.sql.init.mode")).isEqualTo("never");
              assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto"))
                  .isEqualTo("validate");
            });
  }

  @Test
  void productionDisablesSchemaInitialization() {
    runner
        .withPropertyValues("spring.profiles.active=prod")
        .run(
            context -> {
              var environment = context.getEnvironment();
              assertThat(environment.getProperty("spring.flyway.enabled")).isEqualTo("false");
              assertThat(environment.getProperty("spring.sql.init.mode")).isEqualTo("never");
            });
  }
}
