package com.example.transcription.config;

import com.example.transcription.engine.MockTranscriptionEngine;
import com.example.transcription.engine.TranscriptionEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class AppConfig {
    @Bean(destroyMethod = "shutdown")
    public ExecutorService transcriptionExecutor(TranscriptionProperties properties) {
        return Executors.newFixedThreadPool(properties.getProcessing().getExecutor().getThreads());
    }

    @Bean
    public TranscriptionEngine transcriptionEngine(TranscriptionProperties properties) {
        String type = properties.getEngine().getType().toLowerCase(Locale.ROOT).trim();
        return switch (type) {
            case "mock" -> new MockTranscriptionEngine();
            default -> throw new IllegalArgumentException("Unsupported transcription.engine.type: " + properties.getEngine().getType());
        };
    }
}

