package com.example.transcription.jobs;

import com.example.transcription.model.TranscriptionJob;

import java.util.Optional;

public interface TranscriptionJobRepository {
    void create(TranscriptionJob job);

    Optional<TranscriptionJob> findById(String jobId);

    TranscriptionJob update(String jobId, JobUpdater updater);

    interface JobUpdater {
        TranscriptionJob apply(TranscriptionJob current);
    }
}

