package com.example.transcription.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "transcription.processing.async=false",
        "transcription.storage.base-dir=target/test-data",
        "transcription.engine.type=mock",
        "transcription.audio.normalize.enabled=false",
        "transcription.audio.chunking.enabled=false"
})
class TranscriptionControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void upload_then_status_then_result() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.wav",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                "fake-audio".getBytes()
        );

        String responseBody = mvc.perform(multipart("/transcriptions").file(file))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode root = objectMapper.readTree(responseBody);
        String jobId = root.get("jobId").asText();
        assertThat(jobId).isNotBlank();

        mvc.perform(get("/transcriptions/{jobId}", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultUrl").isNotEmpty());

        mvc.perform(get("/transcriptions/{jobId}/result", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segments").isArray())
                .andExpect(jsonPath("$.segments[0].text").isNotEmpty());
    }
}

