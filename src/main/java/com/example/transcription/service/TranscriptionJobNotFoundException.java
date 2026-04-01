package com.example.transcription.service;

public class TranscriptionJobNotFoundException extends RuntimeException {
    public TranscriptionJobNotFoundException(String jobId) {
        super("Transcription job not found: " + jobId);
    }
}

