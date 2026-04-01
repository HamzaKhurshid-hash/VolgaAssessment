package com.example.transcription.model;

import java.util.List;

public record TranscriptionResult(String language, List<TranscriptionSegment> segments, String fullText) {
}

