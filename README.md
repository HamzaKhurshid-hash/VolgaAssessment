# Transcription Pipeline (Spring Boot)

Simple transcription pipeline that:

- Accepts audio uploads (WAV/MP3/etc.)
- Processes transcription asynchronously (job-based)
- Returns a transcript with per-segment timestamps (`start`, `end`, `text`)

This project is designed for an engineering assessment. The default transcription engine is a mock implementation so the service runs without external dependencies, while the architecture supports swapping in Whisper/Vosk/API engines behind an interface.

## Requirements

- Java 17+ (tested with Java 21)
- Maven 3.9+

Optional:

- FFmpeg (only needed if you enable normalization/chunking)

## Run

```bash
mvn spring-boot:run
```

Service starts on `http://localhost:8080`.

## Test

```bash
mvn test
```

## API

### 1) Upload audio (create transcription job)

`POST /transcriptions`  
Consumes: `multipart/form-data` with part name `file`

Example:

```bash
curl -F "file=@sample.mp3" http://localhost:8080/transcriptions
```

Response (`202 Accepted`):

```json
{
  "jobId": "…",
  "statusUrl": "http://localhost:8080/transcriptions/…",
  "acceptedAt": "…"
}
```

### 2) Check job status

`GET /transcriptions/{jobId}`

Example:

```bash
curl http://localhost:8080/transcriptions/{jobId}
```

Response:

```json
{
  "jobId": "…",
  "status": "PENDING|PROCESSING|COMPLETED|FAILED",
  "attempts": 1,
  "error": null,
  "resultUrl": "http://localhost:8080/transcriptions/…/result",
  "updatedAt": "…"
}
```

### 3) Fetch transcript (with timestamps)

`GET /transcriptions/{jobId}/result`

If ready (`200 OK`):

```json
{
  "language": "en",
  "segments": [
    { "start": 0.0, "end": 2.5, "text": "…" }
  ],
  "fullText": "…"
}
```

If not ready/failed (`409 Conflict`):

```json
{ "code": "TRANSCRIPTION_NOT_READY", "message": "Job status: PROCESSING" }
```

### 4) Retry failed job

`POST /transcriptions/{jobId}/retry` (`202 Accepted`)

```bash
curl -X POST http://localhost:8080/transcriptions/{jobId}/retry
```

## Storage

By default, files are stored locally under `data/`:

- Uploaded audio: `data/audio/{jobId}/original.<ext>`
- Normalized audio (optional): `data/audio/{jobId}/normalized.wav`
- Transcript JSON: `data/transcripts/{jobId}.json`

Configure via `transcription.storage.base-dir` in `src/main/resources/application.yml`.

## Configuration

See `src/main/resources/application.yml`:

- `transcription.processing.async`: async processing on/off
- `transcription.processing.executor.threads`: concurrency for transcription jobs
- `transcription.processing.max-attempts` + `initial-backoff-ms`: retry policy
- `transcription.audio.ffmpeg-path`: path to ffmpeg executable (empty disables ffmpeg features)
- `transcription.audio.normalize.*`: normalize to mono 16kHz WAV (optional)
- `transcription.audio.chunking.*`: chunking for long files (optional)
- `transcription.engine.type`: `mock` (default)

## Architecture Notes

- Upload API returns quickly with a `jobId`; transcription runs in a background executor to avoid request timeouts.
- `TranscriptionEngine` abstracts the transcription provider so you can swap in Whisper/Vosk/API without changing the API or job pipeline.

