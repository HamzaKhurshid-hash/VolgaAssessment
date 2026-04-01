package com.example.transcription.jobs;

import com.example.transcription.model.TranscriptionJob;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryTranscriptionJobRepository implements TranscriptionJobRepository {
    private final ConcurrentHashMap<String, TranscriptionJob> jobs = new ConcurrentHashMap<>();

    @Override
    public void create(TranscriptionJob job) {
        jobs.put(job.id(), job);
    }

    @Override
    public Optional<TranscriptionJob> findById(String jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }

    @Override
    public TranscriptionJob update(String jobId, JobUpdater updater) {
        return jobs.compute(jobId, (id, current) -> {
            if (current == null) {
                return null;
            }
            return updater.apply(current);
        });
    }
}

