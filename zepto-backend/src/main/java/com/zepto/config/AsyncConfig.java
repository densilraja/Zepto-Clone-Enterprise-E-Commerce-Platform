package com.zepto.config;

import java.util.Map;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.task.ThreadPoolTaskExecutorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Asynchronous execution for notifications and other after-commit side effects. The MDC (trace id,
 * user id) is copied to the worker thread so asynchronous log lines stay correlated.
 */
@Slf4j
@EnableAsync
@Configuration
public class AsyncConfig implements AsyncConfigurer {

  private final ThreadPoolTaskExecutorBuilder builder;

  /**
   * Creates the configuration.
   *
   * @param builder Spring Boot's executor builder, configured by {@code spring.task.execution.*}
   */
  public AsyncConfig(ThreadPoolTaskExecutorBuilder builder) {
    this.builder = builder;
  }

  /**
   * Executor for {@code @Async} methods.
   *
   * @return the executor
   */
  @Override
  @Bean(name = "applicationTaskExecutor")
  public Executor getAsyncExecutor() {
    ThreadPoolTaskExecutor executor =
        builder.threadNamePrefix("zepto-async-").taskDecorator(mdcPropagatingDecorator()).build();
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.initialize();
    return executor;
  }

  /**
   * Logs exceptions thrown by {@code void} async methods, which would otherwise be lost.
   *
   * @return the handler
   */
  @Override
  public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
    return (ex, method, params) -> log.error("Async task {} failed", method.getName(), ex);
  }

  /**
   * Copies the caller's MDC into the worker thread.
   *
   * @return the task decorator
   */
  static TaskDecorator mdcPropagatingDecorator() {
    return runnable -> {
      Map<String, String> context = MDC.getCopyOfContextMap();
      return () -> {
        if (context != null) {
          MDC.setContextMap(context);
        }
        try {
          runnable.run();
        } finally {
          MDC.clear();
        }
      };
    };
  }
}
