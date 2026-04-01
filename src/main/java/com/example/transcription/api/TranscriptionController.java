package com.example.transcription.api;

import com.example.transcription.model.JobStatus;
import com.example.transcription.model.TranscriptionJob;
import com.example.transcription.service.TranscriptionJobService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/transcriptions")
public class TranscriptionController {
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(".wav", ".mp3", ".m4a", ".aac", ".flac", ".ogg");

    private final TranscriptionJobService jobs;

    public TranscriptionController(TranscriptionJobService jobs) {
        this.jobs = jobs;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CreateTranscriptionResponse> create(@RequestPart("file") MultipartFile file, HttpServletRequest request) {
        validateFile(file);
        TranscriptionJob job = jobs.createJob(file);
        URI statusUrl = ServletUriComponentsBuilder.fromRequestUri(request)
                .path("/{jobId}")
                .buildAndExpand(job.id())
                .toUri();
        return ResponseEntity.accepted().body(new CreateTranscriptionResponse(job.id(), statusUrl.toString(), Instant.now()));
    }

    @GetMapping("/{jobId}")
    public JobStatusResponse getStatus(@PathVariable String jobId) {
        TranscriptionJob job = jobs.getJob(jobId);
        String resultUrl = null;
        if (job.status() == JobStatus.COMPLETED) {
            resultUrl = ServletUriComponentsBuilder.fromCurrentRequestUri()
                    .path("/result")
                    .build()
                    .toUriString();
        }
        return new JobStatusResponse(job.id(), job.status(), job.attempts(), job.errorMessage(), resultUrl, job.updatedAt());
    }

    @GetMapping("/{jobId}/result")
    public ResponseEntity<?> getResult(@PathVariable String jobId) {
        TranscriptionJob job = jobs.getJob(jobId);
        if (job.status() == JobStatus.COMPLETED) {
            return ResponseEntity.ok(job.result());
        }
        if (job.status() == JobStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("TRANSCRIPTION_FAILED", job.errorMessage()));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("TRANSCRIPTION_NOT_READY", "Job status: " + job.status()));
    }

    @PostMapping("/{jobId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void retry(@PathVariable String jobId) {
        jobs.retry(jobId);
    }

    private static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("File is required");
        }
        String name = StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename() : "";
        String ext = extension(name);
        if (StringUtils.hasText(ext) && !SUPPORTED_EXTENSIONS.contains(ext)) {
            throw new InvalidRequestException("Unsupported file extension: " + ext);
        }
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot).toLowerCase(Locale.ROOT);
    }
}

