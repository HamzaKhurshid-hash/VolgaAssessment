package com.example.transcription.storage;

import com.example.transcription.config.TranscriptionProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Service
public class FileStorageService {
    private final Path baseDir;

    public FileStorageService(TranscriptionProperties properties) {
        this.baseDir = Path.of(properties.getStorage().getBaseDir()).toAbsolutePath().normalize();
    }

    public Path storeOriginalAudio(String jobId, MultipartFile file) {
        String originalFilename = StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename() : "audio";
        String ext = extensionOrEmpty(originalFilename);
        Path dir = baseDir.resolve("audio").resolve(jobId);
        Path target = dir.resolve("original" + ext);
        try {
            Files.createDirectories(dir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (IOException e) {
            throw new StorageException("Failed to store uploaded audio", e);
        }
    }

    public Path normalizedAudioPath(String jobId) {
        return baseDir.resolve("audio").resolve(jobId).resolve("normalized.wav");
    }

    public Path transcriptPath(String jobId) {
        return baseDir.resolve("transcripts").resolve(jobId + ".json");
    }

    public void writeTranscript(String jobId, byte[] json) {
        Path path = transcriptPath(jobId);
        try {
            Files.createDirectories(path.getParent());
            Files.write(path, json);
        } catch (IOException e) {
            throw new StorageException("Failed to write transcript", e);
        }
    }

    public byte[] readTranscript(String jobId) {
        Path path = transcriptPath(jobId);
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new StorageException("Failed to read transcript", e);
        }
    }

    private static String extensionOrEmpty(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot).toLowerCase();
    }
}

