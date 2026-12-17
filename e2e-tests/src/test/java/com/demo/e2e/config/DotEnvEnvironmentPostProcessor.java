package com.demo.e2e.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;


public class DotEnvEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final Path[] CANDIDATE_ENV_FILES = {
            Path.of("../llm-agent-service/.env"),
            Path.of(".env"),
    };

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        for (Path path : CANDIDATE_ENV_FILES) {
            if (Files.isRegularFile(path)) {
                Map<String, Object> props = parseDotEnv(path);
                if (!props.isEmpty()) {
                    environment.getPropertySources().addLast(new MapPropertySource("dotenv:" + path, props));
                }
            }
        }
    }

    private Map<String, Object> parseDotEnv(Path path) {
        Map<String, Object> props = new LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(path)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eq).trim();
                String value = stripQuotes(trimmed.substring(eq + 1).trim());
                props.put(key, value);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read .env file: " + path, e);
        }
        return props;
    }

    private String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
