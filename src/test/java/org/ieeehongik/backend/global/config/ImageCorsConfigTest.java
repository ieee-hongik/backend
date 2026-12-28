package org.ieeehongik.backend.global.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class ImageCorsConfigTest {
  @Test
  void acceptsOnlyConfiguredOriginForImageApi() throws Exception {
    try (var context = new AnnotationConfigWebApplicationContext()) {
      context.setServletContext(new MockServletContext());
      context.register(TestConfig.class);
      context.refresh();
      var mvc = MockMvcBuilders.webAppContextSetup(context).build();
      mvc.perform(
              options("/api/v1/files/images/upload-url")
                  .header("Origin", "http://localhost:5173")
                  .header("Access-Control-Request-Method", "POST")
                  .header("Access-Control-Request-Headers", "authorization,content-type"))
          .andExpect(status().isOk())
          .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
          .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
      mvc.perform(
              options("/api/v1/files/images/upload-url")
                  .header("Origin", "https://untrusted.example")
                  .header("Access-Control-Request-Method", "POST"))
          .andExpect(status().isForbidden())
          .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
  }

  @Test
  void rejectsWildcardAndNonOriginConfiguration() {
    assertTrue(new ImageCorsProperties(null).allowedOrigins().isEmpty());
    for (String origin :
        List.of(
            "*",
            "https://example.com/path",
            "https://example.com/",
            "http://example.com",
            "https://user@example.com",
            "https://example.com?x=1")) {
      assertThrows(IllegalArgumentException.class, () -> new ImageCorsProperties(List.of(origin)));
    }
    assertEquals(
        2,
        new ImageCorsProperties(List.of("http://localhost:5173", "https://example.com"))
            .allowedOrigins()
            .size());
  }

  @Test
  void optionalOriginsBindSafelyWithS3Enabled() {
    new org.springframework.boot.test.context.runner.ApplicationContextRunner()
        .withUserConfiguration(ImageCorsConfig.class)
        .withPropertyValues("app.s3.enabled=true", "app.image-cors.allowed-origins=")
        .run(
            context -> {
              assertNull(context.getStartupFailure());
              assertTrue(context.getBean(ImageCorsProperties.class).allowedOrigins().isEmpty());
            });
    new org.springframework.boot.test.context.runner.ApplicationContextRunner()
        .withUserConfiguration(ImageCorsConfig.class)
        .withPropertyValues(
            "app.s3.enabled=true",
            "app.image-cors.allowed-origins=http://localhost:5173,https://example.com")
        .run(
            context -> {
              assertNull(context.getStartupFailure());
              assertEquals(2, context.getBean(ImageCorsProperties.class).allowedOrigins().size());
            });
  }

  @Configuration
  @EnableWebMvc
  static class TestConfig {
    @Bean
    ImageCorsConfig corsConfigurer() {
      return new ImageCorsConfig(new ImageCorsProperties(List.of("http://localhost:5173")));
    }

    @Bean
    TestController controller() {
      return new TestController();
    }
  }

  @RestController
  static class TestController {
    @PostMapping("/api/v1/files/images/upload-url")
    String upload() {
      return "ok";
    }
  }
}
