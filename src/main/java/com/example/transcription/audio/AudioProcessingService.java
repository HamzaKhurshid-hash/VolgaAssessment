package com.example.transcription.audio;

import com.example.transcription.config.TranscriptionProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AudioProcessingService {
    private final TranscriptionProperties properties;

    public AudioProcessingService(TranscriptionProperties properties) {
        this.properties = properties;
    }

    public Path normalizeToWav(Path input, Path outputWav) {
        if (!properties.getAudio().getNormalize().isEnabled()) {
            return input;
        }
        String ffmpeg = ffmpegExecutable();
        if (!StringUtils.hasText(ffmpeg)) {
            return input;
        }
        List<String> command = List.of(
                ffmpeg,
                "-y",
                "-i", input.toString(),
                "-ac", String.valueOf(properties.getAudio().getNormalize().getChannels()),
                "-ar", String.valueOf(properties.getAudio().getNormalize().getSampleRateHz()),
                outputWav.toString()
        );
        run(command);
        return outputWav;
    }

    public List<Path> splitIntoChunks(Path input, Path workingDir) {
        if (!properties.getAudio().getChunking().isEnabled()) {
            return List.of(input);
        }
        String ffmpeg = ffmpegExecutable();
        if (!StringUtils.hasText(ffmpeg)) {
            return List.of(input);
        }
        try {
            Files.createDirectories(workingDir);
        } catch (IOException e) {
            throw new AudioProcessingException("Failed to create chunk working directory", e);
        }

        String pattern = workingDir.resolve("chunk-%03d.wav").toString();
        List<String> command = new ArrayList<>();
        command.add(ffmpeg);
        command.add("-y");
        command.add("-i");
        command.add(input.toString());
        command.add("-f");
        command.add("segment");
        command.add("-segment_time");
        command.add(String.valueOf(properties.getAudio().getChunking().getChunkSeconds()));
        command.add("-c");
        command.add("copy");
        command.add(pattern);
        run(command);

        try (var stream = Files.list(workingDir)) {
            return stream.filter(p -> p.getFileName().toString().startsWith("chunk-") && p.getFileName().toString().endsWith(".wav"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new AudioProcessingException("Failed to list chunk files", e);
        }
    }

    public Path createWorkingDir(Path parent) {
        Path dir = parent.resolve("work-" + UUID.randomUUID());
        try {
            Files.createDirectories(dir);
            return dir;
        } catch (IOException e) {
            throw new AudioProcessingException("Failed to create working directory", e);
        }
    }

    private String ffmpegExecutable() {
        String configured = properties.getAudio().getFfmpegPath();
        if (!StringUtils.hasText(configured)) {
            return null;
        }
        return configured;
    }

    private static void run(List<String> command) {
        Process process;
        try {
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
        } catch (IOException e) {
            throw new AudioProcessingException("Failed to start external process", e);
        }
        try {
            int code = process.waitFor();
            if (code != 0) {
                throw new AudioProcessingException("External process failed with exit code " + code);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AudioProcessingException("External process interrupted", e);
        }
    }
}

