package com.example.transcription.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "transcription")
public class TranscriptionProperties {
    @Valid
    private final Storage storage = new Storage();

    @Valid
    private final Processing processing = new Processing();

    @Valid
    private final Audio audio = new Audio();

    @Valid
    private final Engine engine = new Engine();

    public Storage getStorage() {
        return storage;
    }

    public Processing getProcessing() {
        return processing;
    }

    public Audio getAudio() {
        return audio;
    }

    public Engine getEngine() {
        return engine;
    }

    public static class Storage {
        @NotBlank
        private String baseDir = "data";

        public String getBaseDir() {
            return baseDir;
        }

        public void setBaseDir(String baseDir) {
            this.baseDir = baseDir;
        }
    }

    public static class Processing {
        private boolean async = true;

        @Min(1)
        private int maxAttempts = 3;

        @Min(0)
        private long initialBackoffMs = 500;

        @Valid
        private final Executor executor = new Executor();

        public boolean isAsync() {
            return async;
        }

        public void setAsync(boolean async) {
            this.async = async;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getInitialBackoffMs() {
            return initialBackoffMs;
        }

        public void setInitialBackoffMs(long initialBackoffMs) {
            this.initialBackoffMs = initialBackoffMs;
        }

        public Executor getExecutor() {
            return executor;
        }

        public static class Executor {
            @Min(1)
            private int threads = 4;

            public int getThreads() {
                return threads;
            }

            public void setThreads(int threads) {
                this.threads = threads;
            }
        }
    }

    public static class Audio {
        private String ffmpegPath = "";

        @Valid
        private final Normalize normalize = new Normalize();

        @Valid
        private final Chunking chunking = new Chunking();

        public String getFfmpegPath() {
            return ffmpegPath;
        }

        public void setFfmpegPath(String ffmpegPath) {
            this.ffmpegPath = ffmpegPath;
        }

        public Normalize getNormalize() {
            return normalize;
        }

        public Chunking getChunking() {
            return chunking;
        }

        public static class Normalize {
            private boolean enabled = true;

            @Min(8000)
            private int sampleRateHz = 16000;

            @Min(1)
            private int channels = 1;

            public boolean isEnabled() {
                return enabled;
            }

            public void setEnabled(boolean enabled) {
                this.enabled = enabled;
            }

            public int getSampleRateHz() {
                return sampleRateHz;
            }

            public void setSampleRateHz(int sampleRateHz) {
                this.sampleRateHz = sampleRateHz;
            }

            public int getChannels() {
                return channels;
            }

            public void setChannels(int channels) {
                this.channels = channels;
            }
        }

        public static class Chunking {
            private boolean enabled = false;

            @Min(10)
            private int chunkSeconds = 60;

            public boolean isEnabled() {
                return enabled;
            }

            public void setEnabled(boolean enabled) {
                this.enabled = enabled;
            }

            public int getChunkSeconds() {
                return chunkSeconds;
            }

            public void setChunkSeconds(int chunkSeconds) {
                this.chunkSeconds = chunkSeconds;
            }
        }
    }

    public static class Engine {
        @NotBlank
        private String type = "mock";

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }
    }
}
