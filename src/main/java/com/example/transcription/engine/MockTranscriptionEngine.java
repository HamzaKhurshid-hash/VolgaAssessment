package com.example.transcription.engine;

import com.example.transcription.model.TranscriptionResult;
import com.example.transcription.model.TranscriptionSegment;

import java.nio.file.Path;
import java.util.List;

public class MockTranscriptionEngine implements TranscriptionEngine {
    @Override
    public TranscriptionResult transcribe(Path audioFile) {
        String text = "Mock transcription for " + audioFile.getFileName();
        List<TranscriptionSegment> segments = List.of(
                new TranscriptionSegment(0.0, 2.5, text)
        );
        return new TranscriptionResult("en", segments, text);
    }
}

