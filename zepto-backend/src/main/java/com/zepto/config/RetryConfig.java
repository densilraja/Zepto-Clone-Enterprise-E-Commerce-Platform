package com.zepto.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

/** Enables Spring Retry for calls to external systems (payment gateway, mail, storage). */
@Configuration
@EnableRetry
public class RetryConfig {}
