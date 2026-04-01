package com.example.transcription.api;

import com.example.transcription.model.JobStatus;

import java.time.Instant;

public record JobStatusResponse(
        String jobId,
        JobStatus status,
        int attempts,
        String error,
        String resultUrl,
        Instant updatedAt
) {
}

