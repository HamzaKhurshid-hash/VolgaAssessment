package com.example.transcription.model;

import java.time.Instant;
import java.util.Optional;

public record TranscriptionJob(
        String id,
        JobStatus status,
        Instant createdAt,
        Instant updatedAt,
        int attempts,
        String originalFilename,
        String contentType,
        String storedAudioPath,
        String normalizedAudioPath,
        String transcriptPath,
        String errorMessage,
        TranscriptionResult result
) {
    public Optional<TranscriptionResult> resultOptional() {
        return Optional.ofNullable(result);
    }
}

