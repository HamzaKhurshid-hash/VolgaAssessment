package com.example.transcription.api;

import java.time.Instant;

public record CreateTranscriptionResponse(String jobId, String statusUrl, Instant acceptedAt) {
}

