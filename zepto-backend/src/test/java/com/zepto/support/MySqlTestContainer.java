package com.zepto.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/** One MySQL 8.4 container shared by every Spring test context of the run. */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestContainer {

  /** The shared container, started on first use. */
  @SuppressWarnings("resource")
  static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>(DockerImageName.parse("mysql:8.4"))
          .withDatabaseName("zepto")
          .withUsername("zepto")
          .withPassword("zepto")
          .withCommand("--character-set-server=utf8mb4", "--default-time-zone=+00:00");

  /**
   * Exposes the container as the application's datasource.
   *
   * @return the running container
   */
  @Bean
  @ServiceConnection
  MySQLContainer<?> mysqlContainer() {
    return MYSQL;
  }
}
