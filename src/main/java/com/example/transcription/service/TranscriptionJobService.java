package com.example.transcription.service;

import com.example.transcription.audio.AudioProcessingService;
import com.example.transcription.config.TranscriptionProperties;
import com.example.transcription.engine.TranscriptionEngine;
import com.example.transcription.jobs.TranscriptionJobRepository;
import com.example.transcription.model.JobStatus;
import com.example.transcription.model.TranscriptionJob;
import com.example.transcription.model.TranscriptionResult;
import com.example.transcription.model.TranscriptionSegment;
import com.example.transcription.storage.FileStorageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

@Service
public class TranscriptionJobService {
    private final TranscriptionJobRepository repository;
    private final FileStorageService storage;
    private final AudioProcessingService audioProcessing;
    private final TranscriptionEngine engine;
    private final ExecutorService executor;
    private final TranscriptionProperties properties;
    private final ObjectMapper objectMapper;

    public TranscriptionJobService(
            TranscriptionJobRepository repository,
            FileStorageService storage,
            AudioProcessingService audioProcessing,
            TranscriptionEngine engine,
            ExecutorService executor,
            TranscriptionProperties properties,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.storage = storage;
        this.audioProcessing = audioProcessing;
        this.engine = engine;
        this.executor = executor;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public TranscriptionJob createJob(MultipartFile file) {
        String jobId = UUID.randomUUID().toString();
        Path storedPath = storage.storeOriginalAudio(jobId, file);

        Instant now = Instant.now();
        TranscriptionJob job = new TranscriptionJob(
                jobId,
                JobStatus.PENDING,
                now,
                now,
                0,
                file.getOriginalFilename(),
                file.getContentType(),
                storedPath.toString(),
                null,
                null,
                null,
                null
        );
        repository.create(job);
        submit(jobId);
        return job;
    }

    public TranscriptionJob getJob(String jobId) {
        return repository.findById(jobId).orElseThrow(() -> new TranscriptionJobNotFoundException(jobId));
    }

    public void retry(String jobId) {
        TranscriptionJob job = getJob(jobId);
        if (job.status() != JobStatus.FAILED) {
            return;
        }
        repository.update(jobId, current -> new TranscriptionJob(
                current.id(),
                JobStatus.PENDING,
                current.createdAt(),
                Instant.now(),
                0,
                current.originalFilename(),
                current.contentType(),
                current.storedAudioPath(),
                current.normalizedAudioPath(),
                current.transcriptPath(),
                null,
                null
        ));
        submit(jobId);
    }

    private void submit(String jobId) {
        if (properties.getProcessing().isAsync()) {
            executor.submit(() -> processWithRetry(jobId));
        } else {
            processWithRetry(jobId);
        }
    }

    private void processWithRetry(String jobId) {
        while (true) {
            int attempt = repository.update(jobId, current -> {
                if (current.status() == JobStatus.COMPLETED) {
                    return current;
                }
                return new TranscriptionJob(
                        current.id(),
                        JobStatus.PROCESSING,
                        current.createdAt(),
                        Instant.now(),
                        current.attempts() + 1,
                        current.originalFilename(),
                        current.contentType(),
                        current.storedAudioPath(),
                        current.normalizedAudioPath(),
                        current.transcriptPath(),
                        null,
                        current.result()
                );
            }).attempts();

            try {
                processOnce(jobId);
                return;
            } catch (Exception ex) {
                int maxAttempts = properties.getProcessing().getMaxAttempts();
                if (attempt >= maxAttempts) {
                    repository.update(jobId, current -> new TranscriptionJob(
                            current.id(),
                            JobStatus.FAILED,
                            current.createdAt(),
                            Instant.now(),
                            current.attempts(),
                            current.originalFilename(),
                            current.contentType(),
                            current.storedAudioPath(),
                            current.normalizedAudioPath(),
                            current.transcriptPath(),
                            ex.getMessage(),
                            null
                    ));
                    return;
                }

                long backoffMs = properties.getProcessing().getInitialBackoffMs() * (1L << (attempt - 1));
                sleep(backoffMs);
            }
        }
    }

    private void processOnce(String jobId) throws Exception {
        TranscriptionJob job = getJob(jobId);
        Path original = Path.of(job.storedAudioPath());
        Path normalizedTarget = storage.normalizedAudioPath(jobId);
        Path normalizedOrOriginal = audioProcessing.normalizeToWav(original, normalizedTarget);

        String normalizedPathString = normalizedOrOriginal.equals(original) ? null : normalizedOrOriginal.toString();
        repository.update(jobId, current -> new TranscriptionJob(
                current.id(),
                current.status(),
                current.createdAt(),
                Instant.now(),
                current.attempts(),
                current.originalFilename(),
                current.contentType(),
                current.storedAudioPath(),
                normalizedPathString,
                current.transcriptPath(),
                current.errorMessage(),
                current.result()
        ));

        Path audioForTranscription = normalizedOrOriginal;
        Path parentDir = audioForTranscription.toAbsolutePath().getParent();
        Path workingDir = audioProcessing.createWorkingDir(parentDir);
        List<Path> chunks = audioProcessing.splitIntoChunks(audioForTranscription, workingDir);

        TranscriptionResult merged = mergeChunks(chunks);
        byte[] json = objectMapper.writeValueAsBytes(new StoredTranscript(jobId, merged.language(), merged.segments(), merged.fullText()));
        storage.writeTranscript(jobId, json);

        repository.update(jobId, current -> new TranscriptionJob(
                current.id(),
                JobStatus.COMPLETED,
                current.createdAt(),
                Instant.now(),
                current.attempts(),
                current.originalFilename(),
                current.contentType(),
                current.storedAudioPath(),
                current.normalizedAudioPath(),
                storage.transcriptPath(jobId).toString(),
                null,
                merged
        ));
    }

    private TranscriptionResult mergeChunks(List<Path> chunks) {
        if (chunks.isEmpty()) {
            return new TranscriptionResult("und", List.of(), "");
        }

        List<TranscriptionSegment> mergedSegments = new ArrayList<>();
        String language = null;
        StringBuilder fullText = new StringBuilder();

        int chunkSeconds = properties.getAudio().getChunking().getChunkSeconds();
        for (int i = 0; i < chunks.size(); i++) {
            Path chunk = chunks.get(i);
            TranscriptionResult chunkResult = engine.transcribe(chunk);

            if (language == null) {
                language = chunkResult.language();
            }
            double offset = properties.getAudio().getChunking().isEnabled() ? (double) i * chunkSeconds : 0.0;
            for (TranscriptionSegment segment : chunkResult.segments()) {
                mergedSegments.add(new TranscriptionSegment(
                        segment.start() + offset,
                        segment.end() + offset,
                        segment.text()
                ));
            }
            if (String.valueOf(chunkResult.fullText()).isBlank()) {
                continue;
            }
            if (!fullText.isEmpty()) {
                fullText.append('\n');
            }
            fullText.append(chunkResult.fullText());
        }

        return new TranscriptionResult(language == null ? "und" : language, mergedSegments, fullText.toString());
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record StoredTranscript(String jobId, String language, List<TranscriptionSegment> segments, String text) {
    }
}
