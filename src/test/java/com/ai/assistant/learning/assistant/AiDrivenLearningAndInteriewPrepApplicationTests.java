package com.ai.assistant.learning.assistant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.HttpURLConnection;
import java.net.URL;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiDrivenLearningAndInteriewPrepApplicationTests {

    @Value("${local.server.port}")
    private int port;

    @Test
    void contextLoads() {
    }

    @Test
    void rootServesFrontendWithoutAuthentication() throws Exception {
        assertEquals(200, getStatus("/"));
    }

    @Test
    void frontendRoutesServeTheSpaShellWithoutAuthentication() throws Exception {
        assertSpaShell("/dashboard");
        assertSpaShell("/topics/example");
    }

    @Test
    void topicsEndpointStillRequiresAuthentication() throws Exception {
        assertEquals(401, getStatus("/api/topics"));
    }

    private void assertSpaShell(String path) throws Exception {
        assertEquals(200, getStatus(path));
        assertTrue(getContentType(path).startsWith("text/html"));
    }

    private int getStatus(String path) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("http://localhost:" + port + path).openConnection();
        try {
            connection.setRequestMethod("GET");
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    private String getContentType(String path) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("http://localhost:" + port + path).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.getResponseCode();
            return connection.getContentType();
        } finally {
            connection.disconnect();
        }
    }

}
