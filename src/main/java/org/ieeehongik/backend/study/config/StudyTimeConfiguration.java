package org.ieeehongik.backend.study.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class StudyTimeConfiguration {
  @Bean
  public Clock studyClock() {
    return Clock.systemUTC();
  }
}
