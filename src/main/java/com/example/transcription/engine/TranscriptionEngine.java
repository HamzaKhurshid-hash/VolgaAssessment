package com.example.transcription.engine;

import com.example.transcription.model.TranscriptionResult;

import java.nio.file.Path;

public interface TranscriptionEngine {
    TranscriptionResult transcribe(Path audioFile);
}

