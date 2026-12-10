package com.example.recruitment.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Enables {@code @Async} methods, used to send notification emails (decision P9-10). */
@Configuration
@EnableAsync
public class AsyncConfig {
}
